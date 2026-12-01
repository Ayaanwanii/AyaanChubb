"""Exercise delayed publication and replay using an isolated real Kafka broker."""
import json
import os
import subprocess
import tempfile
import time
import unittest
from pathlib import Path
from zipfile import ZipFile
from api import Client, JAR, ROOT, Server, free_port

class KafkaDeliveryTest(unittest.TestCase):
    def test_decision_survives_outage_and_replay(self):
        port = free_port()
        address = f'127.0.0.1:{port}'
        server = Server(broker=address)
        server.start()
        self.addCleanup(server.close)
        claimant = Client(server.base,'alex')
        staff = Client(server.base,'mira')
        form = dict(market='MY',kind='PROPERTY',incidentDate='2025-01-01',description='Flood damage',amount=3000)
        cid = claimant.expect(201,'POST','/claims',form)['claim']['id']
        path = '/staff/claims/'+cid
        staff.expect(200,'POST',path+'/pickup',{'version':0})
        staff.expect(200,'POST',path+'/decision',dict(version=1,outcome='SETTLED',reason='Repairs',settlement=1600))
        pending = claimant.expect(200,'GET','/claims/'+cid)
        self.assertEqual('SETTLED',pending['claim']['status'])
        self.assertFalse(pending['notified'])
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        log = open(Path(temp.name)/'broker.log','w+')
        self.addCleanup(log.close)
        broker = subprocess.Popen([str(ROOT/'scripts/kafka')],env=dict(os.environ,
            KAFKA_STATE=temp.name,BROKER_PORT=str(port),CONTROLLER_PORT=str(free_port())),
            stdout=log,stderr=subprocess.STDOUT)
        def stop():
            if broker.poll() is None:
                broker.terminate()
                broker.wait(timeout=25)
        self.addCleanup(stop)
        for _ in range(100):
            if claimant.expect(200,'GET','/claims/'+cid)['notified']:
                break
            if broker.poll() is not None:
                log.seek(0)
                self.fail(log.read()[-3000:])
            time.sleep(.5)
        else:
            self.fail('Notice did not arrive after broker start')
        tools = ROOT/'.local/kafka_2.13-4.4.0/bin'
        topic = ['--bootstrap-server',address,'--topic','claims.decisions.v1']
        record = subprocess.check_output([tools/'kafka-console-consumer.sh',*topic,'--from-beginning',
            '--max-messages','1','--timeout-ms','10000'],text=True,timeout=25)
        self.assertEqual(json.loads(record)['claimId'],cid)
        subprocess.run([tools/'kafka-console-producer.sh',*topic],input=record,text=True,check=True,timeout=25)
        for _ in range(10):
            offsets = subprocess.check_output([tools/'kafka-consumer-groups.sh','--bootstrap-server',address,
                '--group','claims-desk-notices','--describe'],text=True,timeout=20)
            if any(line.split()[1:6]==['claims.decisions.v1','0','2','2','0'] for line in offsets.splitlines()):
                break
            time.sleep(.5)
        else:
            self.fail('Consumer did not acknowledge the replay')
        server.stop()
        # Inspect the closed file database to check the exact cardinality after replay.
        with ZipFile(JAR) as packaged:
            dependency = next(name for name in packaged.namelist() if name.startswith('BOOT-INF/lib/h2-') and name.endswith('.jar'))
            jar = packaged.extract(dependency,temp.name)
        result = subprocess.check_output(['java','-cp',str(jar),'org.h2.tools.Shell','-url',
            'jdbc:h2:file:'+server.directory.name+'/data/claims','-user','tester','-password','local-check',
            '-sql','select count(*) as notices from claim_notice;'],text=True)
        self.assertRegex(result,r'(?m)^1\s*$')

if __name__ == '__main__':
    unittest.main(verbosity=2)

"""Run after ./mvnw verify. Every run owns a temporary file database and API process."""
import base64
import concurrent.futures
import http.cookiejar
import json
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import time
import unittest
from urllib.error import HTTPError, URLError
from urllib.request import Request, build_opener, HTTPCookieProcessor

ROOT = Path(__file__).resolve().parents[1]
JAR = ROOT / 'backend/target/desk-0.0.1-SNAPSHOT.jar'

def free_port():
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        return sock.getsockname()[1]

class Server:
    def __init__(self, broker=None):
        self.broker = broker
        self.directory = tempfile.TemporaryDirectory()
        self.port = free_port()
        self.base = f'http://127.0.0.1:{self.port}/api'
        self.log = open(Path(self.directory.name) / 'server.log', 'w+')

    def start(self):
        self.process = subprocess.Popen(['java', '-jar', str(JAR), f'--server.port={self.port}',
            '--spring.datasource.username=tester','--spring.datasource.password=local-check',
            f'--desk.kafka.enabled={str(bool(self.broker)).lower()}',
            f'--spring.kafka.bootstrap-servers={self.broker or "127.0.0.1:9092"}'], cwd=self.directory.name, stdout=self.log, stderr=subprocess.STDOUT)
        for _ in range(120):
            try:
                if build_opener().open(self.base + '/health', timeout=1).status == 200:
                    return
            except (URLError, TimeoutError):
                pass
            if self.process.poll() is not None:
                break
            time.sleep(.25)
        self.log.seek(0)
        raise RuntimeError(self.log.read()[-4000:])

    def stop(self):
        if self.process.poll() is None:
            self.process.terminate()
            self.process.wait(timeout=15)

    def close(self):
        self.stop()
        self.log.close()
        self.directory.cleanup()

class Client:
    def __init__(self, base, user):
        self.base = base
        self.opener = build_opener(HTTPCookieProcessor(http.cookiejar.CookieJar()))
        auth = base64.b64encode(f'{user}:demo-{user}'.encode()).decode()
        self.headers = {'Authorization': 'Basic ' + auth, 'Content-Type':'application/json'}

    def call(self, method, path, data=None):
        if method not in ('GET', 'HEAD'):
            _, csrf = self.call('GET', '/csrf')
            self.headers['X-XSRF-TOKEN'] = csrf['token']
        body = json.dumps(data).encode() if data is not None else None
        req = Request(self.base + path, data=body, method=method, headers=self.headers)
        try:
            response = self.opener.open(req, timeout=8)
        except HTTPError as err:
            response = err
        with response:
            raw = response.read()
            return response.status, json.loads(raw) if raw else None

    def expect(self, status, method, path, data=None):
        actual, result = self.call(method, path, data)
        if actual != status:
            raise AssertionError((method, path, actual, result))
        return result

class ClaimsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = Server()
        cls.server.start()
        cls.addClassCleanup(cls.server.close)

    def setUp(self):
        self.alex, self.sam, self.mira, self.lee = [
            Client(self.server.base, name) for name in ['alex','sam','mira','lee']]
        self.form = dict(market='MY', kind='PROPERTY', amount=3000,
            incidentDate='2025-05-01', description='Water damaged the kitchen wall.')

    def test_intake(self):
        self.assertEqual(6,len(self.alex.expect(200,'GET','/markets')))
        claim = self.alex.expect(201,'POST','/claims',self.form)['claim']
        path = '/claims/' + claim['id']
        self.assertEqual('SUBMITTED',claim['status'])
        self.alex.expect(400,'POST','/claims',dict(self.form,amount=-3))
        self.sam.expect(404,'GET',path)
        self.mira.expect(403,'POST','/claims',self.form)
        self.alex.expect(403,'GET','/staff/claims')
        before = self.alex.expect(200,'GET','/claims/mine')
        self.alex.expect(400,'POST','/claims',dict(self.form,market='XX'))
        self.assertEqual(before,self.alex.expect(200,'GET','/claims/mine'))
        self.server.stop()
        self.server.start()
        detail = self.alex.expect(200,'GET',path)
        self.assertEqual(claim,detail['claim'])
        self.assertEqual(1,len(detail['timeline']))

    def test_workflow(self):
        claim = self.alex.expect(201,'POST','/claims',self.form)['claim']
        path = '/staff/claims/' + claim['id']
        self.assertIn(claim['id'], [c['id'] for c in self.mira.expect(200,'GET','/staff/claims')])
        def pickup(client):
            return client.call('POST',path+'/pickup',{'version':0})[0]
        with concurrent.futures.ThreadPoolExecutor(2) as pool:
            results = list(pool.map(pickup, [self.mira,self.lee]))
        self.assertEqual([200,409], sorted(results))
        officer, other = (self.mira,self.lee) if results[0] == 200 else (self.lee,self.mira)
        other.expect(403,'PUT',path+'/assessment',{'version':1,'reserve':2000})
        officer.expect(200,'PUT',path+'/assessment',{'version':1,'reserve':2000})
        question = officer.expect(200,'POST',path+'/questions',{'version':2,'text':'Which room?'})
        reply = f"/claims/{claim['id']}/questions/{question['questionId']}/reply"
        self.sam.expect(404,'POST',reply,{'version':3,'text':'Kitchen'})
        officer.expect(409,'POST',path+'/decision',dict(version=3,outcome='REJECTED',reason='Pending'))
        self.alex.expect(200,'POST',reply,{'version':3,'text':'Kitchen'})
        self.alex.expect(409,'POST',reply,{'version':3,'text':'Duplicate'})
        decision = dict(version=4,outcome='SETTLED',reason='Repairs approved',settlement=1600)
        officer.expect(200,'POST',path+'/decision',decision)
        officer.expect(409,'POST',path+'/decision',decision)
        detail = self.alex.expect(200,'GET','/claims/'+claim['id'])
        self.assertEqual(('SETTLED',1600,None,6), (detail['claim']['status'],detail['settlement'],detail['reserve'],len(detail['timeline'])))
        second = self.sam.expect(201,'POST','/claims',dict(self.form,kind='MOTOR',market='SG'))['claim']
        path = '/staff/claims/' + second['id']
        officer.expect(200,'POST',path+'/pickup',{'version':0})
        officer.expect(400,'POST',path+'/decision',dict(version=1,outcome='SETTLED',reason='Missing amount'))
        officer.expect(200,'POST',path+'/decision',dict(version=1,outcome='REJECTED',reason='Outside cover'))
        self.assertEqual('Outside cover',self.sam.expect(200,'GET','/claims/'+second['id'])['reason'])

    def test_dashboard(self):
        def dashboard():
            return self.mira.expect(200,'GET','/staff/dashboard')
        def submit(market):
            return self.alex.expect(201,'POST','/claims',dict(self.form,market=market))['claim']['id']
        def exposure(view):
            return {r['currency']:(r['reserve'],r['unestimated']) for r in view['exposure']}
        base = dashboard()
        claim, second = submit('MY'), submit('SG')
        path, sg = '/staff/claims/'+claim, '/staff/claims/'+second
        self.assertEqual(base['unassigned']+2, dashboard()['unassigned'])
        self.mira.expect(200,'POST',path+'/pickup',{'version':0})
        self.lee.expect(200,'POST',sg+'/pickup',{'version':0})
        self.mira.expect(200,'PUT',path+'/assessment',{'version':1,'reserve':2000})
        assessed = dashboard()
        self.assertEqual((2000,0),exposure(assessed)['MYR'])
        self.assertEqual((0,1),exposure(assessed)['SGD'])
        self.assertEqual(base['byOfficer']['mira']+1,assessed['byOfficer']['mira'])
        self.mira.expect(200,'POST',path+'/decision',dict(version=2,outcome='SETTLED',settlement=1600,reason='Approved'))
        final = dashboard()
        self.assertNotIn('MYR',exposure(final))
        self.assertEqual(exposure(assessed)['SGD'],exposure(final)['SGD'])
        self.assertEqual(base['settled']+1,final['settled'])
        self.assertEqual(assessed['open']-1,final['open'])
        self.alex.expect(403,'GET','/staff/dashboard')

    def test_seed_motor_review(self):
        import importlib.util
        spec = importlib.util.spec_from_file_location('seed_demo', ROOT/'scripts/seed_demo.py')
        demo = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(demo)
        ref = demo.seed(self.server.base)
        self.assertEqual(ref,demo.seed(self.server.base))
        matches = [c for c in self.mira.expect(200,'GET','/staff/claims') if c['reference']==ref]
        self.assertEqual(1,len(matches))
        self.assertEqual(('IN_REVIEW','mira','SGD'),(matches[0]['status'],matches[0]['assignee'],matches[0]['currency']))

if __name__ == '__main__':
    unittest.main(verbosity=2)

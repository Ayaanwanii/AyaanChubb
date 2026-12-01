"""Start an isolated API, single broker and Angular server for the browser journey."""
import contextlib
import os
import subprocess
import tempfile
import time
from pathlib import Path
from urllib.request import urlopen
from urllib.error import URLError
from api import Server, ROOT, free_port

def stop(process):
    if process.poll() is None:
        process.terminate()
        process.wait(timeout=25)

with tempfile.TemporaryDirectory() as state, contextlib.ExitStack() as stack:
    log=stack.enter_context(open(Path(state)/'services.log','w+'))
    broker_port, controller_port, ui_port = free_port(), free_port(), free_port()
    broker=subprocess.Popen([str(ROOT/'scripts/kafka')],env=dict(os.environ,KAFKA_STATE=state,
        BROKER_PORT=str(broker_port),CONTROLLER_PORT=str(controller_port)),stdout=log,stderr=log)
    stack.callback(stop,broker)
    server=Server(broker=f'127.0.0.1:{broker_port}')
    server.start()
    stack.callback(server.close)
    base=f'http://127.0.0.1:{ui_port}'
    ui=subprocess.Popen([str(ROOT/'frontend/node_modules/.bin/ng'),'serve','--port',str(ui_port)],
        cwd=ROOT/'frontend',env=dict(os.environ,NG_CLI_ANALYTICS='false',
        CLAIMS_API=server.base.removesuffix('/api')),stdout=log,stderr=log)
    stack.callback(stop,ui)
    for _ in range(180):
        try:
            with urlopen(base+'/api/health',timeout=2) as response:
                if b'"up"' in response.read():
                    break
        except (URLError,TimeoutError):
            pass
        if ui.poll() is not None or broker.poll() is not None:
            log.seek(0)
            raise RuntimeError(log.read()[-3000:])
        time.sleep(.3)
    else:
        log.seek(0)
        raise RuntimeError('Angular startup timed out: '+log.read()[-3000:])
    subprocess.run(['node','checks/journey.mjs'],cwd=ROOT/'frontend',check=True,
        env=dict(os.environ,DESK_UI=base))

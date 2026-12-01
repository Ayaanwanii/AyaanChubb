"""Prepare one fictional motor claim in Mira's review queue through the local API."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'checks'))
from api import Client

def seed(base='http://127.0.0.1:8080/api'):
    claimant = Client(base, 'sam')
    officer = Client(base, 'mira')
    description = 'Demo motor case: damage to the rear bumper while parked.'
    for item in claimant.expect(200, 'GET', '/claims/mine'):
        detail = claimant.expect(200, 'GET', '/claims/' + item['id'])
        if detail['description'] == description and item['status'] in ('SUBMITTED','IN_REVIEW') and item['assignee'] in (None, 'mira'):
            claim = item
            break
    else:
        claim = claimant.expect(201, 'POST', '/claims', dict(kind='MOTOR', market='SG',
            incidentDate='2025-05-01', description=description, amount=850))['claim']
    if claim['status'] == 'SUBMITTED':
        officer.expect(200, 'POST', '/staff/claims/' + claim['id'] + '/pickup', {'version':claim['version']})
    return claim['reference']

if __name__ == '__main__':
    print('Motor claim ready for review:', seed())

"""Shared FIFO for cooperating Codex sessions. No checkout or index changes."""
import argparse
import datetime
import json
import re
import subprocess
import time
import uuid

REF = 'refs/heads/codex-queue'
REPO = 'Kirities/arcane_repository'
USERS = ('Kirities', 'zli241707-droid')


def git(*args, data=None):
    return subprocess.check_output(['git', *args], input=None if data is None else data.encode('utf8')).decode('utf8').strip()


def require(ok, msg):
    if not ok:
        raise SystemExit('STOP: ' + msg)


def snapshot():
    # Pin the observed tip even if another session appends during fetch.
    head = git('ls-remote', '--exit-code', 'origin', REF).split()[0]
    git('fetch', '-q', '--no-tags', '--no-write-fetch-head', 'origin', head)
    state = json.loads(git('show', head + ':queue.json'))
    require(state['schema'] == 1, 'unknown queue format')
    return head, state


def publish(parent, state, event):
    raw = json.dumps(state, indent=2) + '\n'
    blob = git('hash-object', '-w', '--stdin', data=raw)
    tree = git('mktree', data='100644 blob ' + blob + '\tqueue.json\n')
    parents = ['-p', parent] if parent else []
    commit = git('-c', 'user.name=Arcane Queue', '-c',
                 'user.email=queue@users.noreply.github.com',
                 'commit-tree', tree, *parents, '-m', event)
    # Each proposal is a unique child of the observed tip. Git rejects competing
    # non-fast-forward updates. Never force, rebase or delete this branch.
    if subprocess.run(['git', 'push', '-q', 'origin', commit + ':' + REF]).returncode:
        return False
    return True


def change(state, user, action, ticket, run):
    q = state['waiting']
    idx = next((i for i, t in enumerate(q) if t['id'] == ticket), None)
    if idx is None:
        require(action == 'join' and ticket not in state['closed'], 'unknown or closed ticket')
        q.append(dict(id=ticket, owner=user,
                      queued=datetime.datetime.now(datetime.timezone.utc).isoformat()))
        return 'QUEUED'
    require(q[idx]['owner'] == user, 'different account')
    if action == 'join':
        return 'EXISTS'
    if action == 'cancel':
        require('run' not in q[idx], 'cannot cancel active work')
    else:
        require(run and re.fullmatch('[0-9a-f]{32}', run), 'supply a unique run ID')
        if action == 'claim':
            if idx or 'run' in q[0]:
                return 'WAIT'
            q[0]['run'] = run
            return 'ACQUIRED'
        require(idx == 0 and q[0].get('run') == run, 'lock mismatch')
        if action == 'check':
            return 'HELD'
        require(action == 'finish', 'invalid action')
    if action == 'finish':
        main = git('ls-remote', '--exit-code', 'origin', 'refs/heads/main').split()[0]
        state['last_completed'] = dict(id=ticket, owner=user, main=main,
                                       completed=datetime.datetime.now(datetime.timezone.utc).isoformat())
    state['closed'].append(q.pop(idx)['id'])
    return 'CLOSED'


def transact(user, action, ticket, run=None):
    for attempt in range(6):
        head, state = snapshot()
        result = change(state, user, action, ticket, run)
        if result in ('WAIT', 'HELD', 'EXISTS'):
            return result
        event = ' '.join([action, user, ticket, uuid.uuid4().hex])
        if action == 'finish':
            event = f"Completed {ticket} by {user} at {state['last_completed']['main']} " + event
        if publish(head, state, event):
            return result
        time.sleep(.2 * (attempt + 1))
    raise SystemExit('STOP: queue update failed, inspect status before retrying')


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('action', choices=['id', 'status', 'join', 'claim', 'check', 'finish', 'cancel'])
    p.add_argument('ticket', nargs='?')
    p.add_argument('run', nargs='?')
    a = p.parse_args()
    if a.action == 'id':
        print(uuid.uuid4().hex)
        return
    for opts in [[], ['--push']]:
        url = git('remote', 'get-url', *opts, 'origin').removesuffix('.git')
        require(url in ('https://github.com/' + REPO, 'git@github.com:' + REPO), 'wrong origin')
    if a.action == 'status':
        state = snapshot()[1]
        print(json.dumps(dict(last_completed=state.get('last_completed'),
                              waiting=state['waiting']), indent=2))
        return
    require(a.ticket and re.fullmatch('[0-9a-f]{32}', a.ticket), 'invalid ticket')
    user = subprocess.check_output(['gh', 'api', 'user', '--jq', '.login'], text=True).strip()
    require(user in USERS, 'unexpected GitHub account')
    print(transact(user, a.action, a.ticket, a.run))


if __name__ == '__main__':
    main()

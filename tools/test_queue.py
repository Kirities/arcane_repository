"""Run with python3 tools/test_queue.py. Only temporary Git repositories are used."""
import concurrent.futures
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

import importlib.util

spec = importlib.util.spec_from_file_location('arcane_queue', Path(__file__).with_name('arcane_queue.py'))
queue = importlib.util.module_from_spec(spec)
spec.loader.exec_module(queue)


class QueueTest(unittest.TestCase):
    def test_race(self):
        with tempfile.TemporaryDirectory() as temp:
            self.addCleanup(os.chdir, os.getcwd())
            root = Path(temp)
            queue.git('init', '-q', '--bare', str(root / 'remote'))
            for name in ['a', 'b']:
                queue.git('init', '-q', str(root / name))
                os.chdir(root / name)
                queue.git('remote', 'add', 'origin', str(root / 'remote'))
            self.assertTrue(queue.publish(None, dict(schema=1, waiting=[], closed=[]), 'Initialize'))

            initial = queue.snapshot()[0]
            queue.git('push', '-q', 'origin', initial + ':refs/heads/main')

            def race(action):
                def worker(pair):
                    n, name = pair
                    command = ('import arcane_queue as q; '
                               f'print(q.transact(q.USERS[{n}],"{action}","{name*32}","{name*32}"))')
                    command = f'import sys; sys.path.insert(0,{str(root)!r}); ' + command
                    return subprocess.check_output([os.sys.executable, '-c', command],
                                                   cwd=root / name, text=True).strip()
                with concurrent.futures.ThreadPoolExecutor(2) as pool:
                    return sorted(pool.map(worker, enumerate(['a', 'b'])))

            (root / 'arcane_queue.py').write_bytes(Path(queue.__file__).read_bytes())
            self.assertEqual(race('join'), ['QUEUED', 'QUEUED'])
            self.assertEqual(race('claim'), ['ACQUIRED', 'WAIT'])
            first, second = queue.snapshot()[1]['waiting']
            a, b = first['id'], second['id']
            owner, other = first['owner'], second['owner']
            self.assertEqual(queue.transact(owner, 'claim', a, 'c'*32), 'WAIT')
            self.assertEqual(queue.transact(owner, 'check', a, a), 'HELD')
            for user, action, run in [(other, 'finish', a), (owner, 'finish', b),
                                      (owner, 'cancel', None)]:
                with self.assertRaises(SystemExit):
                    queue.transact(user, action, a, run)
            self.assertEqual(queue.transact(owner, 'finish', a, a), 'CLOSED')
            with self.assertRaises(SystemExit):
                queue.transact(owner, 'join', a)
            self.assertEqual(queue.transact(other, 'claim', b, b), 'ACQUIRED')
            self.assertEqual(queue.transact(other, 'finish', b, b), 'CLOSED')
            final = queue.snapshot()[1]
            self.assertEqual(final['waiting'], [])
            self.assertEqual(final['last_completed']['id'], b)
            self.assertEqual(final['last_completed']['main'], initial)
            os.chdir(self.start)

    def setUp(self):
        self.start = os.getcwd()


if __name__ == '__main__':
    unittest.main()

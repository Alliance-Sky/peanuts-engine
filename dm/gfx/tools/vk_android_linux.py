#!/usr/bin/env python3
# Linux wrapper for vk_android_build.py: launches the portable Ryujinx shader translator via dotnet
# (tool_lock.xlate_command) and forwards all arguments directly to vk_android_build.py.
import os, runpy, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__))
BUILD = os.path.join(HERE, 'vk_android_build.py')

if HERE not in sys.path:
    sys.path.insert(0, HERE)
import tool_lock

_orig_popen = subprocess.Popen

def _popen(args, *a, **kw):
    if isinstance(args, (list, tuple)) and args and os.path.basename(str(args[0])) == 'dmsh_xlate':
        cmd = tool_lock.xlate_command(str(args[0]))
        args = list(cmd) + list(args[1:])
    return _orig_popen(args, *a, **kw)

if __name__ == '__main__':
    subprocess.Popen = _popen
    sys.argv[0] = BUILD
    runpy.run_path(BUILD, run_name='__main__')

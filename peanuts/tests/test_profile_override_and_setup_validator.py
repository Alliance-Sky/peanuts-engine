"""JVM + source-invariant tests for ProfileOverride (all-active multi-profile support)
and SetupValidator (pure-JDK keys/firmware/Game/Update/DLC validation)."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
APP = REPO / 'android/app/src'
MAIN_JAVA = APP / 'main/java/dev/nxnative/android'
JVM_TEST = APP / 'jvmtest/java/dev/nxnative/android'

BUILD_CONFIG_STUB = """package dev.nxnative.android;
public final class BuildConfig {
    public static final String NX_PROFILES = "";
    public static final String NX_DMSH_VK_CHAIN = "c0ffee000001";
    public static final String NX_DMSH_VK_ABI = "abc123abc123";
    public static final String NX_DMSH_VK_ABI_COMPAT = "";
}
"""


class SourceInvariants(unittest.TestCase):
    def test_pure_java_no_android_or_org_json_imports(self):
        for name in ('ProfileOverride.java', 'SetupValidator.java', 'DumpLayout.java', 'Nup.java', 'Json.java'):
            src = (MAIN_JAVA / name).read_text(encoding='utf-8')
            self.assertNotIn('import android.', src, f'{name} must remain free of android.* imports')
            self.assertNotIn('import org.json.', src, f'{name} must remain pure JDK (use dev.nxnative.android.Json)')


@unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'no JDK')
class JvmTests(unittest.TestCase):
    def test_profile_override_jvm(self):
        with tempfile.TemporaryDirectory(prefix='profile_override_') as t:
            tmp = Path(t)
            stub = tmp / 'BuildConfig.java'
            stub.write_text(BUILD_CONFIG_STUB, encoding='utf-8')
            out = tmp / 'classes'
            out.mkdir()
            subprocess.run([
                'javac', '-encoding', 'UTF-8', '-Xlint:all,-try', '-Werror', '-d', str(out),
                str(MAIN_JAVA / 'ProfileOverride.java'),
                str(MAIN_JAVA / 'Profile.java'),
                str(stub),
                str(JVM_TEST / 'ProfileOverrideJvmTest.java'),
            ], check=True)
            r = subprocess.run(
                ['java', '-cp', str(out), 'dev.nxnative.android.ProfileOverrideJvmTest'],
                capture_output=True, text=True,
            )
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertRegex(r.stdout, r'^ok \d+')

    def test_setup_validator_jvm(self):
        with tempfile.TemporaryDirectory(prefix='setup_validator_') as t:
            tmp = Path(t)
            stub = tmp / 'BuildConfig.java'
            stub.write_text(BUILD_CONFIG_STUB, encoding='utf-8')
            out = tmp / 'classes'
            out.mkdir()
            srcs = [
                MAIN_JAVA / f'{n}.java'
                for n in (
                    'Json', 'Zstd', 'Nup', 'Nsp', 'ProfileOverride', 'Profile',
                    'ShaderLibs', 'Pack', 'BuildCheck', 'RomfsCheck', 'DumpLayout', 'SetupValidator',
                )
            ]
            subprocess.run([
                'javac', '-encoding', 'UTF-8', '-Xlint:all,-try', '-Werror', '-d', str(out),
                *map(str, srcs),
                str(stub),
                str(JVM_TEST / 'SetupValidatorJvmTest.java'),
            ], check=True)
            r = subprocess.run(
                ['java', '-cp', str(out), 'dev.nxnative.android.SetupValidatorJvmTest'],
                capture_output=True, text=True,
            )
            self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
            self.assertRegex(r.stdout, r'^ok \d+')


if __name__ == '__main__':
    unittest.main()

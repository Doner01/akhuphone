"""Offline safety tests: never call GitHub or push tags."""
import importlib.util
from contextlib import redirect_stdout
from io import StringIO
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
import zipfile

SPEC = importlib.util.spec_from_file_location("release", Path(__file__).parents[1] / "release.py")
release = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(release)


class LocalRepo(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.previous = Path.cwd()
        os.chdir(self.temp.name)
        self.addCleanup(self.temp.cleanup)
        self.addCleanup(os.chdir, self.previous)
        self.git("init", "-b", "main")
        self.git("config", "user.email", "offline@example.test")
        self.git("config", "user.name", "Offline fixture")
        Path("gradle.properties").write_text("version=2.0.1\n")
        self.git("add", ".")
        self.git("commit", "-m", "fixture")
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")
        self.git("tag", "v2.0.1")

    def git(self, *args):
        return release.run("git", *args)

    def test_matching_tag_on_main(self):
        self.assertEqual(release.validate("v2.0.1"), "2.0.1")

    def test_annotated_tag_on_main(self):
        self.git("tag", "-f", "-a", "v2.0.1", "-m", "fixture tag")
        self.assertEqual(release.validate("v2.0.1"), "2.0.1")

    def test_version_mismatch(self):
        with self.assertRaisesRegex(ValueError, "must match"):
            release.validate("v2.0.2")

    def test_malformed_or_prerelease_tags(self):
        for tag in ("2.0.1", "v2.0", "v02.0.1", "v2.0.1-rc1", "v2.0.1;echo bad"):
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                release.validate(tag)

    def test_duplicate_version_property(self):
        Path("gradle.properties").write_text("version=2.0.1\nversion=2.0.1\n")
        with self.assertRaises(ValueError):
            release.validate("v2.0.1")

    def test_tag_not_on_main(self):
        Path("new").touch()
        self.git("add", ".")
        self.git("commit", "-m", "unmerged fixture")
        self.git("tag", "-f", "v2.0.1")
        with self.assertRaises(subprocess.CalledProcessError):
            release.validate("v2.0.1")

    def test_checkout_is_not_tagged_commit(self):
        self.git("commit", "--allow-empty", "-m", "different commit")
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")
        with self.assertRaisesRegex(ValueError, "tagged commit"):
            release.validate("v2.0.1")

    def make_jars(self):
        paths = []
        for name, marker in (("mod", "fabric.mod.json"), ("server", "plugin.yml")):
            path = Path(f"AkhuPhone-{name}-2.0.1.jar")
            with zipfile.ZipFile(path, "w") as archive:
                archive.writestr(marker, "fixture")
            paths.append(path)
        return paths

    def test_exact_jars_only(self):
        expected = self.make_jars()
        Path("minecraft.jar").write_text("never upload")
        Path("AkhuPhone-mod-2.0.1-sources.jar").write_text("never upload")
        self.assertEqual(release.jars("2.0.1", "."), expected)

    def test_missing_jar(self):
        self.make_jars()[1].unlink()
        with self.assertRaisesRegex(ValueError, "Missing"):
            release.jars("2.0.1", ".")

    def test_corrupt_jar(self):
        self.make_jars()[0].write_text("not a jar")
        with self.assertRaises(zipfile.BadZipFile):
            release.jars("2.0.1", ".")

    def test_wrong_jar(self):
        self.make_jars()
        with zipfile.ZipFile("AkhuPhone-mod-2.0.1.jar", "w") as archive:
            archive.writestr("not-the-mod", "")
        with self.assertRaisesRegex(ValueError, "Invalid"):
            release.jars("2.0.1", ".")

    def fake_github(self, existing=False, fail_upload=None, incomplete=False):
        self.calls = []
        self.uploads = []
        self.paths = self.make_jars()

        def fake_upload(endpoint, path):
            if len(self.uploads) == fail_upload:
                raise RuntimeError("simulated upload failure")
            self.uploads.append((endpoint, path))

        upload_patch = patch.object(release, "upload", side_effect=fake_upload)
        upload_patch.start()
        self.addCleanup(upload_patch.stop)

        def fake(*args, **kwargs):
            self.calls.append((args, kwargs))
            if args[0] == "git":
                return "fixture-commit"
            if "--slurp" in args:
                return json.dumps([[{"tag_name": "v2.0.1", "draft": True}]] if existing else [[]])
            method = args[args.index("--method") + 1]
            if method == "POST":
                self.assertTrue(json.loads(kwargs["input"])["draft"])
                return '{"id": 42}'
            if method == "GET":
                assets = [{"name": p.name, "size": p.stat().st_size, "state": "uploaded"} for p in self.paths]
                return json.dumps(assets[:1] if incomplete else assets)
            if method == "PATCH":
                self.assertEqual(len(self.uploads), 2)
                self.assertEqual(json.loads(kwargs["input"]),
                                 {"draft": False, "prerelease": False, "make_latest": "true"})
                return "{}"
            raise AssertionError(args)
        return fake

    def patches(self):
        return [args for args, _ in self.calls if "PATCH" in args]

    def test_complete_draft_then_latest(self):
        with patch.object(release, "run", side_effect=self.fake_github()), redirect_stdout(StringIO()):
            release.publish("v2.0.1", "2.0.1", self.paths, "fixture/repo")
        self.assertEqual(len(self.patches()), 1)
        self.assertTrue(all(endpoint.endswith("/42") for endpoint, _ in self.uploads))

    def test_existing_release_never_modified(self):
        for draft in (True, False):
            with self.subTest(draft=draft):
                fake = self.fake_github(existing=True)

                def existing(*args, **kwargs):
                    result = fake(*args, **kwargs)
                    return result.replace('"draft": true', f'"draft": {str(draft).lower()}')

                with patch.object(release, "run", side_effect=existing):
                    with self.assertRaisesRegex(ValueError, "already exists"):
                        release.publish("v2.0.1", "2.0.1", self.paths, "fixture/repo")
                self.assertEqual(len(self.calls), 1)

    def test_either_upload_failure_never_publishes(self):
        for failed in (0, 1):
            with self.subTest(upload=failed):
                with patch.object(release, "run", side_effect=self.fake_github(fail_upload=failed)):
                    with self.assertRaisesRegex(RuntimeError, "upload failure"):
                        release.publish("v2.0.1", "2.0.1", self.paths, "fixture/repo")
                self.assertFalse(self.patches())

    def test_missing_attached_asset_never_publishes(self):
        with patch.object(release, "run", side_effect=self.fake_github(incomplete=True)):
            with self.assertRaisesRegex(ValueError, "incomplete"):
                release.publish("v2.0.1", "2.0.1", self.paths, "fixture/repo")
        self.assertFalse(self.patches())

    def test_api_failure_never_creates_release(self):
        with patch.object(release, "run", side_effect=RuntimeError("API denied")) as run:
            with self.assertRaises(RuntimeError):
                release.publish("v2.0.1", "2.0.1", [], "fixture/repo")
        self.assertEqual(run.call_count, 1)

    def test_upload_uses_exact_asset_endpoint(self):
        from io import BytesIO
        path = self.make_jars()[0]
        with patch.dict(os.environ, {"GH_TOKEN": "offline-fixture"}), \
             patch.object(release.urllib.request, "urlopen", return_value=BytesIO(b"{}")) as opened:
            release.upload("repos/fixture/repo/releases/42", path)
        request = opened.call_args.args[0]
        self.assertEqual(request.full_url,
                         "https://uploads.github.com/repos/fixture/repo/releases/42/assets"
                         "?name=AkhuPhone-mod-2.0.1.jar")
        self.assertEqual(request.get_method(), "POST")
        self.assertEqual(request.data, path.read_bytes())
        self.assertEqual(opened.call_args.kwargs["timeout"], 120)

    def test_stage_uses_allowlist(self):
        import sys
        paths = self.make_jars()
        for path, folder in zip(paths, ("client/build/libs", "server/build/libs")):
            Path(folder).mkdir(parents=True)
            path.replace(Path(folder) / path.name)
        Path("client/build/libs/minecraft.jar").write_text("not for release")
        with patch.object(sys, "argv", ["release.py", "stage", "--tag", "v2.0.1"]):
            release.main()
        self.assertEqual({p.name for p in Path("release-assets").iterdir()},
                         {p.name for p in paths})

    def test_missing_jar_blocks_before_github(self):
        import sys
        Path("release-assets").mkdir()
        with patch.object(sys, "argv", ["release.py", "publish", "--tag", "v2.0.1"]), \
             patch.dict(os.environ, {"GITHUB_REPOSITORY": "fixture/repo"}), \
             patch.object(release, "publish") as publish:
            with self.assertRaisesRegex(ValueError, "Missing"):
                release.main()
        publish.assert_not_called()

    def test_unexpected_asset_blocks_before_github(self):
        import sys
        Path("release-assets").mkdir()
        for path in self.make_jars():
            path.replace(Path("release-assets") / path.name)
        Path("release-assets/minecraft.jar").touch()
        with patch.object(sys, "argv", ["release.py", "publish", "--tag", "v2.0.1"]), \
             patch.dict(os.environ, {"GITHUB_REPOSITORY": "fixture/repo"}), \
             patch.object(release, "publish") as publish:
            with self.assertRaisesRegex(ValueError, "Unexpected"):
                release.main()
        publish.assert_not_called()


if __name__ == "__main__":
    unittest.main()

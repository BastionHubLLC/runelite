import hashlib
import json
import tempfile
import unittest
from pathlib import Path

from create_rsprox_bootstrap import build_bootstrap, write_bootstrap


class CreateRsproxBootstrapTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.client_jar = Path(self.temp_dir.name) / "client-1.10.51.jar"
        self.client_jar.write_bytes(b"modified RuneLite client")
        self.bootstrap = {
            "version": "1.10.51",
            "artifacts": [
                {
                    "name": "client-1.10.51.jar",
                    "path": "https://repo.runelite.net/client-1.10.51.jar",
                    "hash": "upstream-hash",
                    "size": 1,
                    "diffs": [{"from": "client-1.10.50.jar"}],
                },
                {"name": "runelite-api-1.10.51-runtime.jar", "path": "https://repo.runelite.net/api.jar"},
            ],
        }

    def tearDown(self):
        self.temp_dir.cleanup()

    def test_replaces_only_client_artifact_and_removes_official_diffs(self):
        client_url = (
            "https://github.com/BastionHubLLC/runelite/releases/download/alter-client/"
            "client-1.10.51.jar"
        )

        result = build_bootstrap(self.bootstrap, self.client_jar, client_url)

        client = result["artifacts"][0]
        self.assertEqual(client_url, client["path"])
        self.assertEqual(hashlib.sha256(self.client_jar.read_bytes()).hexdigest(), client["hash"])
        self.assertEqual(self.client_jar.stat().st_size, client["size"])
        self.assertNotIn("diffs", client)
        self.assertEqual(
            self.bootstrap["artifacts"][0]["path"],
            "https://repo.runelite.net/client-1.10.51.jar",
        )
        self.assertEqual(result["artifacts"][1], self.bootstrap["artifacts"][1])

    def test_writes_bootstrap_and_companion_checksum(self):
        output_dir = Path(self.temp_dir.name) / "dist"
        bootstrap = build_bootstrap(
            self.bootstrap,
            self.client_jar,
            "https://example.com/client-1.10.51.jar",
        )

        write_bootstrap(bootstrap, output_dir)

        bootstrap_path = output_dir / "bootstrap.json"
        data = bootstrap_path.read_bytes()
        self.assertEqual(bootstrap, json.loads(data))
        self.assertEqual(
            hashlib.sha256(data).hexdigest(),
            (output_dir / "bootstrap.json.sha256").read_text(encoding="ascii").strip(),
        )

    def test_rejects_wrong_base_version(self):
        self.bootstrap["version"] = "1.10.50"

        with self.assertRaises(ValueError):
            build_bootstrap(self.bootstrap, self.client_jar, "https://example.com/client.jar")

    def test_rejects_duplicate_client_entries(self):
        self.bootstrap["artifacts"].append(dict(self.bootstrap["artifacts"][0]))

        with self.assertRaises(ValueError):
            build_bootstrap(self.bootstrap, self.client_jar, "https://example.com/client.jar")

    def test_rejects_official_or_insecure_artifact_urls(self):
        with self.assertRaises(ValueError):
            build_bootstrap(self.bootstrap, self.client_jar, "https://static.runelite.net/client.jar")

        with self.assertRaises(ValueError):
            build_bootstrap(self.bootstrap, self.client_jar, "http://example.com/client.jar")


if __name__ == "__main__":
    unittest.main()
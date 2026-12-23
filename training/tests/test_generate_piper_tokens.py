import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from generate_piper_tokens import render_tokens


class GeneratePiperTokensTest(unittest.TestCase):
    def test_sorts_sparse_ids_without_renumbering(self):
        config = {
            "num_symbols": 8,
            "phoneme_id_map": {"aa": [5], "_": [0], "ch": [3]},
        }
        self.assertEqual(render_tokens(config), "_ 0\nch 3\naa 5\n")

    def test_rejects_duplicate_ids(self):
        config = {"num_symbols": 4, "phoneme_id_map": {"a": [1], "b": [1]}}
        with self.assertRaisesRegex(ValueError, "duplicate token ID"):
            render_tokens(config)

    def test_rejects_multi_id_mapping(self):
        config = {"num_symbols": 4, "phoneme_id_map": {"a": [1, 2]}}
        with self.assertRaisesRegex(ValueError, "exactly one"):
            render_tokens(config)

    def test_rejects_out_of_range_id(self):
        config = {"num_symbols": 4, "phoneme_id_map": {"a": [4]}}
        with self.assertRaisesRegex(ValueError, "outside"):
            render_tokens(config)

    def test_rejects_missing_symbol_count(self):
        with self.assertRaisesRegex(ValueError, "num_symbols"):
            render_tokens({"phoneme_id_map": {"a": [1]}})


if __name__ == "__main__":
    unittest.main()

#!/usr/bin/env python3
# =============================================================================
# SYNWAVE - tools/test_studio_parity.py
# Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
# GPL-3.0-or-later - see LICENSE
# =============================================================================
"""Tests of the guard of parity with SYNWAVE-STUDIO, on small made up sources."""
import json
import unittest

import check_studio_parity as parity


class ReadingSources(unittest.TestCase):
    def test_kotlin_routes_take_constants_and_variables(self):
        code = 'private const val UPDATE = "/api/admin/update"\n' \
               'a("$UPDATE/github"); b("/api/stations/$id/listen"); c("/api/x/${encode(id, "UTF-8")}?rows=1"); d("/api/stations/" + id)'
        self.assertEqual(parity.app_routes(code),
                         {"/api/admin/update", "/api/admin/update/github", "/api/stations/{}/listen", "/api/x/{}"})

    def test_types_give_the_paths_of_their_fields(self):
        types = parity.studio_types('export interface A { one: string; two?: { three: number }; four: "x" | "y" }')
        self.assertEqual(types, {"A": ["one", "two", "two.three", "four"]})

    def test_a_reason_is_asked_of_both_lists_and_only_one_may_hold_a_key(self):
        problems = []
        parity.absent({"routes_left_out": {"/a": "short"}, "routes_pending": {"/a": "not done on the phone yet"}}, "routes", problems)
        self.assertEqual(len(problems), 2)


class TheList(unittest.TestCase):
    def test_every_entry_has_its_reason_and_every_file_exists(self):
        manifest = json.loads(parity.read(parity.MANIFEST))
        problems = []
        for section in ("areas", "routes", "types"):
            parity.absent(manifest, section, problems)
        for name, rule in manifest["types"].items():
            parity.absent(rule, "fields", problems)
            parity.app_code(rule["in"])
        self.assertEqual(problems, [])


if __name__ == "__main__":
    unittest.main()

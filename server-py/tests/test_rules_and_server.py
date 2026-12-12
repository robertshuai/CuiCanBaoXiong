import unittest

from gemguild_server.rules import (
    MAX_TOKENS,
    RuleRejected,
    apply_action,
    choose_ai_action,
    load_default_deck,
    new_match,
)


class PythonRulesTest(unittest.TestCase):
    def test_deck_loads_90_cards_and_10_patrons(self) -> None:
        cards, patrons = load_default_deck()
        self.assertEqual(len(cards), 90)
        self.assertEqual(len(patrons), 10)

    def test_scaling_2_to_6_players(self) -> None:
        s2 = new_match("p2", seed=1, player_count=2)
        self.assertEqual(s2.supply["CRIMSON"], 4)
        self.assertEqual(len(s2.market[1]), 4)

        s6 = new_match("p6", seed=1, player_count=6)
        self.assertEqual(s6.supply["CRIMSON"], 10)
        self.assertEqual(s6.supply["GOLD"], 7)
        self.assertEqual(len(s6.patrons), 7)
        self.assertEqual(len(s6.market[1]), 5)

    def test_take_2_requires_4(self) -> None:
        state = new_match("m1", seed=42, starting_seat_override=0)
        apply_action(state, 0, {"type": "take_2_same", "color": "CRIMSON"})
        self.assertEqual(state.supply["CRIMSON"], 2)
        with self.assertRaises(RuleRejected) as ctx:
            apply_action(state, 1, {"type": "take_2_same", "color": "CRIMSON"})
        self.assertEqual(ctx.exception.code, "NEED_4_TO_TAKE_2")

    def test_reserve_without_gold_and_player_view_redaction(self) -> None:
        state = new_match("m2", seed=42, starting_seat_override=0, player_count=4)
        state.supply["GOLD"] = 0
        apply_action(state, 0, {"type": "reserve_public", "tier": 1, "slotIndex": 0})
        v0 = state.to_player_view(0)
        v2 = state.to_player_view(2)
        self.assertEqual(len(v0["self"]["reserved"]), 1)
        opp0 = next(o for o in v2["opponents"] if o["seat"] == 0)
        self.assertEqual(opp0["reservedCount"], 1)

    def test_discard_over_10_blocks_turn_until_resolved(self) -> None:
        state = new_match("m3", seed=42, starting_seat_override=0)
        state.players[0].tokens.update({"CRIMSON": 3, "AZURE": 3, "EMERALD": 3})
        apply_action(state, 0, {"type": "take_3_different", "colors": ["CRIMSON", "AZURE", "VIOLET"]})
        self.assertEqual(state.pending_phase, "DISCARD_TOKENS")
        self.assertEqual(state.current_seat, 0)
        apply_action(state, 0, {"type": "discard_tokens", "tokens": {"CRIMSON": 1, "AZURE": 1}})
        self.assertEqual(state.pending_phase, "NONE")
        self.assertEqual(state.current_seat, 1)
        self.assertEqual(state.players[0].total_tokens(), MAX_TOKENS)

    def test_6_player_ai_full_game_to_victory(self) -> None:
        state = new_match("full6", seed=20261211, starting_seat_override=0, player_count=6)
        steps = 0
        while state.status == "IN_PROGRESS" and steps < 800:
            steps += 1
            seat = state.current_seat
            diff = "HARD" if seat % 2 == 0 else "NORMAL"
            act = choose_ai_action(state, seat, diff)
            apply_action(state, seat, act)
        self.assertEqual(state.status, "FINISHED")
        self.assertTrue(len(state.action_log) > 0)


if __name__ == "__main__":
    unittest.main()

"""Testes do diário de progresso."""

from chesstier.coach.journal import ProgressJournal


def test_record_game_updates_profile(tmp_path) -> None:
    db = tmp_path / "progress.db"
    journal = ProgressJournal(db)
    profile_before = journal.get_profile()
    journal.record_game(
        result="1-0",
        pgn='[Event "test"]',
        user_color="white",
        engine_elo=1200,
        analysis={"recurring_themes": ["Tática"]},
    )
    profile_after = journal.get_profile()
    assert profile_after.games_played == profile_before.games_played + 1
    assert profile_after.wins == profile_before.wins + 1
    assert "Tática" in profile_after.recurring_mistakes

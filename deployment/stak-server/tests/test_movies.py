import pytest

from core import movies
from core.matching import Candidate
from core.rules import rule_from_dict, rule_to_dict
from core.traits import parse_traits


def movie_rule(**overrides):
    payload = {
        "ruleId": "movie-tt1234567",
        "kind": "movie",
        "series": {"imdb": "tt1234567", "name": "A Movie"},
        "enabled": True,
        "createdOn": "2026-01-01",
        "resolutionMode": "2160_preferred",
        "resolutionWaitHours": 72,
        "releaseTypes": ["WEB-DL", "BluRay", "Remux"],
        "checkMinutes": 60,
    }
    payload.update(overrides)
    return rule_from_dict(payload)


def candidate(text):
    return Candidate(name=text, release_text=text, size_bytes=9 * 1024 ** 3,
                     info_hash="a" * 40, source_identity="x", provider="test",
                     traits=parse_traits(text, 9 * 1024 ** 3))


def test_movie_rules_round_trip_and_keep_kind():
    rule = movie_rule()
    assert rule.kind == "movie"
    assert rule.watched_seasons == ()
    assert rule_to_dict(rule)["kind"] == "movie"


def test_series_is_still_the_default_kind():
    rule = rule_from_dict({"ruleId": "x", "series": {"imdb": "tt1234567"}})
    assert rule.kind == "series"


def test_unknown_kind_is_rejected():
    with pytest.raises(ValueError):
        movie_rule(kind="anime")


def test_4k_movie_is_accepted_when_cached():
    rule = movie_rule()
    release = candidate("A.Movie.2026.2160p.WEB-DL.DDP5.1.HDR.mkv")
    assert movies.accepts(release, rule, {"a" * 40}, 1_800_000_000) is None


def test_1080p_waits_for_the_4k_window():
    rule = movie_rule()
    release = candidate("A.Movie.2026.1080p.WEB-DL.DDP5.1.mkv")
    early = 1_767_260_000  # 2026-01-01, inside the 72h 4K window
    assert "4K window" in (movies.accepts(release, rule, {"a" * 40}, early) or "")
    late = early + 100 * 3600
    assert movies.accepts(release, rule, {"a" * 40}, late) is None


def test_uncached_or_low_resolution_movies_are_rejected():
    rule = movie_rule(resolutionMode="2160_only")
    four_k = candidate("A.Movie.2026.2160p.WEB-DL.mkv")
    assert "not confirmed TorBox-cached" in (movies.accepts(four_k, rule, set(), 1_800_000_000) or "")
    hd = candidate("A.Movie.2026.720p.WEB-DL.mkv")
    assert "4K-only" in (movies.accepts(hd, rule, {"a" * 40}, 1_800_000_000) or "")


def test_release_type_and_size_rules_apply_to_movies():
    rule = movie_rule(releaseTypes=["Remux"], maxEpisodeGb=1.0)
    release = candidate("A.Movie.2026.2160p.WEB-DL.mkv")
    assert movies.accepts(release, rule, {"a" * 40}, 1_800_000_000) is not None

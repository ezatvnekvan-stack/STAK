
from core.matching import Candidate, preference_key
from core.rules import rule_from_dict
from core.traits import parse_traits


def _candidate(text):
    size = 8 * 1024 ** 3
    return Candidate(name=text, release_text=text, size_bytes=size, info_hash="a" * 40,
                     source_identity="x", provider="test", traits=parse_traits(text, size))


def _rule(prefer):
    return rule_from_dict({"ruleId": "r", "kind": "movie",
                           "series": {"imdb": "tt1234567", "name": "A Movie"},
                           "preferDynamicRange": prefer})


def test_resolution_wins_by_default():
    sdr_4k = _candidate("A.Movie.2026.2160p.WEB-DL.mkv")
    dv_1080 = _candidate("A.Movie.2026.1080p.WEB-DL.DV.mkv")
    rule = _rule(False)
    assert preference_key(sdr_4k, rule) > preference_key(dv_1080, rule)


def test_dynamic_range_can_outrank_resolution():
    sdr_4k = _candidate("A.Movie.2026.2160p.WEB-DL.mkv")
    dv_1080 = _candidate("A.Movie.2026.1080p.WEB-DL.DV.mkv")
    rule = _rule(True)
    assert preference_key(dv_1080, rule) > preference_key(sdr_4k, rule)


def test_the_flag_round_trips_through_the_payload():
    from core.rules import rule_to_dict
    assert rule_to_dict(_rule(True))["preferDynamicRange"] is True
    assert rule_to_dict(_rule(False))["preferDynamicRange"] is False

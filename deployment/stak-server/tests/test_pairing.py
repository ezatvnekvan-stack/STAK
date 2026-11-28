import pytest

from core.security import PAIR_ALPHABET, pair_code, pair_digest
from core.store import Store


def test_pair_code_is_normalised_and_validated():
    assert pair_code(" abcd-efgh ") == "ABCDEFGH"
    assert pair_code("ABCD EFGH") == "ABCDEFGH"
    for bad in ("", "short", "ABCD-EFG", "ABCD-EFGHI", "ABCD-EF1H"):
        with pytest.raises(ValueError):
            pair_code(bad)
    assert len(PAIR_ALPHABET) == 32
    assert "0" not in PAIR_ALPHABET and "1" not in PAIR_ALPHABET
    assert "I" not in PAIR_ALPHABET and "O" not in PAIR_ALPHABET


def test_pair_codes_are_single_use(tmp_path):
    store = Store(str(tmp_path / "state.db"))
    try:
        digest = pair_digest("ABCD-EFGH")
        store.create_pair_code(digest, ttl=60)
        assert store.consume_pair_code(digest) is True
        assert store.consume_pair_code(digest) is False
    finally:
        store.close()


def test_expired_pair_code_is_rejected(tmp_path):
    store = Store(str(tmp_path / "state.db"))
    try:
        digest = pair_digest("ZXCV-BNMQ")
        store.create_pair_code(digest, ttl=-1)
        assert store.consume_pair_code(digest) is False
    finally:
        store.close()


def test_unknown_pair_code_is_rejected(tmp_path):
    store = Store(str(tmp_path / "state.db"))
    try:
        assert store.consume_pair_code(pair_digest("QQQQ-QQQQ")) is False
    finally:
        store.close()

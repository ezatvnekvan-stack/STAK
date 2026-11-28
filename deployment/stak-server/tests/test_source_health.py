import time

from core.store import Store


def test_success_resets_failures_and_reopens_the_source(tmp_path):
    store = Store(str(tmp_path / "state.db"))
    try:
        store.source_failed("addons", RuntimeError("timeout"))
        assert store.source_available("addons") is False
        store.source_ok("addons")
        assert store.source_available("addons") is True
        health = {row["name"]: row for row in store.source_health()}
        assert health["addons"]["successes"] == 1
        assert health["addons"]["failures"] == 0
    finally:
        store.close()


def test_backoff_grows_with_consecutive_failures(tmp_path):
    store = Store(str(tmp_path / "state.db"))
    try:
        first = store.source_failed("torznab", RuntimeError("boom"))
        second = store.source_failed("torznab", RuntimeError("boom"))
        assert second > first
        assert store.source_available("torznab") is False
        row = {r["name"]: r for r in store.source_health()}["torznab"]
        assert row["failures"] == 2
        assert "boom" not in (row["last_error"] or "")  # only the exception type is stored
    finally:
        store.close()


def test_unknown_sources_are_available(tmp_path):
    store = Store(str(tmp_path / "state.db"))
    try:
        assert store.source_available("never-seen") is True
        assert store.source_health() == []
    finally:
        store.close()


def test_a_disabled_source_reopens_when_its_window_passes(tmp_path):
    store = Store(str(tmp_path / "state.db"))
    try:
        until = store.source_failed("addons", RuntimeError("x"))
        assert store.source_available("addons", at=until - 1) is False
        assert store.source_available("addons", at=until + 1) is True
    finally:
        store.close()

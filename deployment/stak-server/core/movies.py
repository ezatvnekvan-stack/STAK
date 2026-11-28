"""Movie acceptance for Auto-add.

A movie rule reuses the same honesty rules as episodes: cached-only, no
uncertain traits, no guessing. It differs in one place only - there is no
episode identity to prove, so a release is accepted when it satisfies the
quality profile and is confirmed TorBox-cached.
"""

from __future__ import annotations

import datetime as dt

from . import matching
from . import rules as rules_mod
from .matching import RES_1080, RES_2160


def _started_at(rule) -> float:
    try:
        return dt.datetime.combine(dt.date.fromisoformat(str(rule.created_on)), dt.time.min,
                                   tzinfo=dt.timezone.utc).timestamp()
    except (TypeError, ValueError):
        return 0.0


def _resolution(rule, traits, now: float) -> str | None:
    mode = rule.resolution_mode
    if mode == rules_mod.RESOLUTION_2160_ONLY:
        if traits.resolution_rank != RES_2160:
            return f"resolution {traits.resolution.lower()} does not satisfy 4K-only"
        return None
    if mode == rules_mod.RESOLUTION_1080_ONLY:
        if traits.resolution_rank != RES_1080:
            return f"resolution {traits.resolution.lower()} does not satisfy 1080p-only"
        return None
    if traits.resolution_rank == RES_2160:
        return None
    if traits.resolution_rank == RES_1080:
        cutoff = _started_at(rule) + rule.resolution_wait_hours * 3600
        if now < cutoff:
            return "waiting for the 4K window before accepting 1080p"
        return None
    return f"resolution {traits.resolution.lower()} not allowed"


def accepts(candidate, rule, cached: set[str], now: float) -> str | None:
    """Return a rejection reason, or None when the movie release is acceptable."""
    traits = candidate.resolved()
    checks = (
        lambda: matching._type_matched(traits, rule.release_types) if rule.release_types else None,
        lambda: _resolution(rule, traits, now),
        lambda: matching._size_ok(traits, rule),
        lambda: matching._trait_check(traits, rule),
        lambda: matching._language_check(traits, rule),
        lambda: matching._cache_check(candidate, cached),
    )
    for check in checks:
        reason = check()
        if reason:
            return reason
    return None


def preference_key(candidate, rule) -> tuple:
    return matching.preference_key(candidate, rule)

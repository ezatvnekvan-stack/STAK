import pytest

import filter_server as legacy
from server.organizer import NeedsIdentity, OrganizedFilter, _release_folder


@pytest.fixture
def organized(tmp_path):
    source = tmp_path / "source"
    source.mkdir()
    lib = OrganizedFilter({"source_root": str(source), "output_root": str(tmp_path / "library"),
        "target_root": "/media/zurg/__all__", "db": str(tmp_path / "filter.db"),
        "token": "fixture-token-" * 4, "torbox_key": "fixture-account", "layout": "organized"})
    lib.worker_alive = True
    yield lib
    lib.db.close()


def release(lib, folder, names, size_offset=0):
    files = []
    for index, name in enumerate(names):
        path = lib.source / folder / name
        path.parent.mkdir(parents=True, exist_ok=True)
        size = 20 + index + size_offset
        path.write_bytes(b"x" * size)
        files.append({"name": f"{folder}/{name}", "size": size})
    return files


def approve(lib, torrent_id="1", hash_="a" * 40, kind="series", title="A Show"):
    return lib.approve({"id": torrent_id, "scope": lib.scope, "hash": hash_, "name": title,
                        "type": kind, "approved": True,
                        "media": {"imdb": "tt0001234", "title": title, "year": 2026}})


def torrent(torrent_id, hash_, files, finished=True, name="release"):
    return {"id": torrent_id, "hash": hash_, "name": name, "download_finished": finished, "files": files}


def test_reason_codes_are_stable():
    assert legacy.reason_code("Source mapping is missing or ambiguous") == "source_mapping"
    assert legacy.reason_code("Duplicate filenames need explicit mapping") == "duplicate_filenames"
    assert legacy.reason_code("Choose Movies or Series") == "needs_type"
    assert legacy.reason_code("Episode number missing from video filename") == "needs_episode"
    assert legacy.reason_code("Waiting for TorBox completion") == "waiting_completion"
    assert legacy.reason_code("Zurg mount unavailable") == "mount_unavailable"
    assert legacy.reason_code("Mapped file is no longer in the source") == "mapping_stale"
    assert legacy.reason_code("Something unexpected") == "waiting"


def test_queue_reports_state_reason_and_retry(organized):
    lib = organized
    approve(lib)
    lib.update("1", "processing", "Waiting for TorBox completion")
    item = lib.get("1")
    assert item["state"] == "processing"
    assert item["reason"] == "waiting_completion"
    queue = lib.queue()
    assert [row["id"] for row in queue] == ["1"]
    assert queue[0]["reason"] == "waiting_completion"
    assert queue[0]["updated"] > 0
    lib.retry("1")
    assert lib.get("1")["state"] == "pending"
    assert lib.get("1")["reason"] == ""
    assert lib.queue()[0]["note"] == "Retry requested"


def test_published_items_leave_the_queue(organized):
    lib = organized
    approve(lib)
    lib.update("1", "published", "Published", "")
    assert lib.queue() == []


def test_release_folder_prefers_the_hash_named_folder(organized):
    lib = organized
    hash_ = "b" * 40
    files = release(lib, f"{hash_}-release", ["Show.S01E01.mkv"])
    release(lib, "some-other-release", ["Other.S01E01.mkv"])
    groups = legacy.index_source(lib.source)
    folder, matched = _release_folder(groups, torrent("1", hash_, files), hash_)
    assert folder == f"{hash_}-release"
    assert matched == "hash"


def test_candidates_list_unparsed_files_and_resolve_teaches_the_planner(organized):
    lib = organized
    hash_ = "c" * 40
    files = release(lib, f"{hash_}-release", ["Show.1080p.mkv"])  # no episode marker
    approve(lib, hash_=hash_)
    item = torrent("1", hash_, files)
    lib.catalog = lambda: {"1": item}
    found = lib.candidates("1")
    assert found["folder"] == f"{hash_}-release"
    assert found["matched"] == "hash"
    assert found["items"][0]["file"] == f"{hash_}-release/Show.1080p.mkv"
    assert found["items"][0]["episode"] is None

    groups = legacy.index_source(lib.source)
    with pytest.raises(NeedsIdentity):
        lib.plan(lib.get("1"), item, groups)

    lib.resolve("1", {"file": f"{hash_}-release/Show.1080p.mkv", "season": 2, "episode": 5})
    assert lib.get("1")["state"] == "pending"
    key, title, folder, planned = lib.plan(lib.get("1"), item, groups)
    names = [link.name for link, _target in planned]
    assert any("S02E05" in name for name in names), names
    assert all(str(link) for link, _target in planned)


def test_resolve_accepts_a_whole_season_pack_in_one_request(organized):
    lib = organized
    hash_ = "d" * 40
    names = ["Show.S01E01.mkv", "Show.S01E02.mkv"]
    files = release(lib, f"{hash_}-pack", names)
    approve(lib, hash_=hash_)
    item = torrent("1", hash_, files)
    lib.catalog = lambda: {"1": item}
    lib.resolve("1", {"files": [
        {"file": f"{hash_}-pack/Show.S01E01.mkv", "season": 1, "episode": 1},
        {"file": f"{hash_}-pack/Show.S01E02.mkv", "season": 1, "episode": 2},
    ]})
    planned = lib.plan(lib.get("1"), item, legacy.index_source(lib.source))[3]
    names = sorted(link.name for link, _target in planned if link.suffix == ".mkv")
    assert any("S01E01" in name for name in names)
    assert any("S01E02" in name for name in names)


def test_resolve_rejects_files_outside_the_release(organized):
    lib = organized
    hash_ = "e" * 40
    files = release(lib, f"{hash_}-release", ["Show.S01E01.mkv"])
    release(lib, "unrelated", ["Other.S01E01.mkv"])
    approve(lib, hash_=hash_)
    lib.catalog = lambda: {"1": torrent("1", hash_, files)}
    with pytest.raises(ValueError):
        lib.resolve("1", {"file": "unrelated/Other.S01E01.mkv", "season": 1, "episode": 1})


def test_resolve_requires_episode_identity_for_series(organized):
    lib = organized
    hash_ = "f" * 40
    files = release(lib, f"{hash_}-release", ["Show.1080p.mkv"])
    approve(lib, hash_=hash_)
    lib.catalog = lambda: {"1": torrent("1", hash_, files)}
    with pytest.raises(ValueError):
        lib.resolve("1", {"file": f"{hash_}-release/Show.1080p.mkv"})


def test_selftest_reports_every_check(organized):
    result = organized.selftest()
    checks = {check["id"]: check for check in result["checks"]}
    assert {"source", "output", "database", "torbox", "jellyfin", "disk"} <= set(checks)
    assert checks["source"]["ok"] is True
    assert checks["output"]["ok"] is True
    assert checks["database"]["ok"] is True
    assert checks["torbox"]["ok"] is True
    assert checks["jellyfin"]["ok"] is False
    assert result["ok"] is True

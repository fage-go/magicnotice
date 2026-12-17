#!/usr/bin/env python3
"""Run dependency-free home pin/date tests and exercise the actual DAO SQL in memory."""
import pathlib
import re
import sqlite3
import subprocess
import tempfile

repo = pathlib.Path(__file__).resolve().parents[2]
src = repo / "app/src/main/java/com/zhangshuo/magicnotice"
with tempfile.TemporaryDirectory(prefix="magicnotice-home-tests-") as classes:
    subprocess.run(["javac", "-d", classes, *(str(src / p) for p in (
        "db/model/NotificationApp.java", "ui/model/PinnedAppOrder.java",
        "util/HomeCleanupCutoff.java")), str(repo / "tools/tests/HomeChangesCheck.java")], check=True)
    subprocess.run(["java", "-cp", classes, "HomeChangesCheck"], check=True)

dao = (src / "db/dao/NotificationDataDao.java").read_text()
where = "".join(re.findall(r'"([^"]+)"', re.search(r'String HOME_CLEANUP_FILTER = (.*?);', dao, re.S)[1]))
queries = []
for match in re.finditer(r'@Query\("([^"]*)"\s*\+ HOME_CLEANUP_FILTER(?:\s*\+ "([^"]*)")?\)', dao):
    queries.append(match[1] + where + (match[2] or ""))
preview, find, delete = queries
db = sqlite3.connect(":memory:")
db.execute("CREATE TABLE notificationdata(id INTEGER PRIMARY KEY, packageName TEXT, ruleId INTEGER, postTime INTEGER, lock INTEGER, iconPath TEXT, picturePath TEXT, logoPath TEXT)")
db.executemany("INSERT INTO notificationdata(id, packageName, ruleId, postTime, lock) VALUES (?, ?, ?, ?, ?)", [
    (1, "app.a", 7, 998, 0), (2, "app.a", 7, 999, 0),  # eligible and exact boundary
    (3, "app.a", 7, 1000, 0), (4, "app.a", 7, 999, 1), # selected day + locked
    (5, "app.b", 7, 999, 0), (6, "app.a", 9, 999, 0),  # excluded by app + rule
])
args = dict(pkgSize=1, pkgs="app.a", ruleSize=1, rules=7, cutoff=999)
count, watermark = db.execute(preview, args).fetchone()
assert (count, watermark) == (2, 2)
assert db.execute(preview, dict(args, pkgSize=0, ruleSize=0)).fetchone() == (4, 6)
assert db.execute("SELECT COUNT(*) FROM notificationdata").fetchone()[0] == 6 # preview never deletes
db.execute("INSERT INTO notificationdata(id, packageName, ruleId, postTime, lock) VALUES (7, 'app.a', 7, 998, 0)")   # after preview
args["lastId"] = watermark
assert [r[0] for r in db.execute(find, args)] == [1, 2]
db.execute("UPDATE notificationdata SET lock = 1 WHERE id = 2")
assert len(db.execute(find, args).fetchall()) != count                      # demands another confirmation
db.execute("UPDATE notificationdata SET lock = 0 WHERE id = 2")
assert len(db.execute(find, args).fetchall()) == count
db.execute("UPDATE notificationdata SET iconPath='shared-logo', picturePath='old-only' WHERE id=1")
db.execute("UPDATE notificationdata SET picturePath='shared-picture' WHERE id=2")
db.execute("UPDATE notificationdata SET logoPath='shared-logo' WHERE id=3")
db.execute("UPDATE notificationdata SET iconPath='shared-picture' WHERE id=4")
db.execute(delete, args)
assert [r[0] for r in db.execute("SELECT id FROM notificationdata ORDER BY id")] == [3, 4, 5, 6, 7]
print("PASS: preview, filters, date boundary, locks, changed-count guard and snapshot watermark (SQLite in memory)")

reference_query = re.search(r'@Query\(("SELECT iconPath .*?)\)\n\s+List<String> findReferencedHomeCleanupMedia', dao, re.S)[1]
reference_sql = "".join(re.findall(r'"([^"]+)"', reference_query))
candidates = ("shared-logo", "shared-picture", "old-only")
reference_sql = reference_sql.replace(":paths", ", ".join("?" for _ in candidates))
referenced = {r[0] for r in db.execute(reference_sql, candidates * 3)}
assert referenced == {"shared-logo", "shared-picture"}
assert set(candidates) - referenced == {"old-only"}
print("PASS: shared assets kept when referenced by current-day or locked rows")

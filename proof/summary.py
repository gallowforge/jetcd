import glob, re, sys
import xml.etree.ElementTree as ET

# Reads the JUnit XML files Gradle wrote and prints every execution of every test case.
total = passed = failed = skipped = 0
causes = {}
stamps = []
etcd_ts = []
for path in sorted(glob.glob(sys.argv[1] + "/TEST-*.xml")):
    suite = ET.parse(path).getroot()
    stamps.append(suite.get("name") + " started " + suite.get("timestamp", "?"))
    out = suite.findtext("system-out") or ""
    m = re.search(r'"ts":"([^"]+)"', out)
    if m:
        etcd_ts.append(suite.get("name") + " first etcd log line ts " + m.group(1))
    for case in suite.findall("testcase"):
        total += 1
        bad = case.find("failure")
        if bad is None:
            bad = case.find("error")
        if case.find("skipped") is not None:
            skipped += 1
            outcome = "SKIPPED"
        elif bad is not None:
            failed += 1
            text = (bad.get("message") or "") + "\n" + (bad.text or "")
            outcome = "FAILED  " + " ".join(text.split())[:160]
            for line in text.splitlines():
                if re.search(r"Certificate(Expired|NotYetValid)Exception|NotAfter|certificate has expired|PKIX", line):
                    key = " ".join(line.split())[:200]
                    causes[key] = causes.get(key, 0) + 1
        else:
            passed += 1
            outcome = "passed"
        print("  %s.%s: %s" % (case.get("classname"), case.get("name"), outcome))
for s in stamps:
    print("  suite clock: " + s)
for s in etcd_ts:
    print("  etcd clock:  " + s)
for key, n in causes.items():
    print("  cause (%d lines): %s" % (n, key))
print("executions: %d  passed: %d  failed: %d  skipped: %d" % (total, passed, failed, skipped))

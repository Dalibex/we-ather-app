"""Lista los tests que fallan en los informes de Surefire y Failsafe: python fallos.py <target>."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

total = 0
fallan = []
for carpeta in ("surefire-reports", "failsafe-reports"):
    for xml in sorted((Path(sys.argv[1]) / carpeta).glob("TEST-*.xml")):
        for caso in ET.parse(xml).getroot().iter("testcase"):
            total += 1
            if caso.find("failure") is not None or caso.find("error") is not None:
                fallan.append(f'{Path(xml).stem.split(".")[-1]}.{caso.get("name")}')
print(f"total={total} fallan={len(fallan)}")
for f in fallan:
    print("  " + f)

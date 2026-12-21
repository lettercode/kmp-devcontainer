#!/usr/bin/env python3

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


source_properties = Path(sys.argv[1])
license_source = Path(sys.argv[2])
package_xml = Path(sys.argv[3])
revision = next(
    (
        line.partition("=")[2]
        for line in source_properties.read_text(encoding="utf-8").splitlines()
        if line.startswith("Pkg.Revision=")
    ),
    "",
)
revision_parts = revision.split(".")
if not 1 <= len(revision_parts) <= 3 or any(
    not re.fullmatch(r"[0-9]+", part) for part in revision_parts
):
    raise SystemExit(f"Invalid Android command-line tools revision: {revision!r}")

license_element = ET.parse(license_source).find(
    "./{*}license[@id='android-sdk-license']"
)
if (
    license_element is None
    or license_element.attrib.get("type") != "text"
    or not license_element.text
    or not license_element.text.strip()
):
    raise SystemExit(f"Missing Android SDK license in {license_source}")
license_element.tail = None
license_xml = ET.tostring(license_element, encoding="unicode")

revision_names = ("major", "minor", "micro")
revision_values = revision_parts + ["0"] * (2 - len(revision_parts))
revision_xml = "\n".join(
    f"      <{name}>{value}</{name}>"
    for name, value in zip(revision_names, revision_values)
)

package_xml.write_text(
    f'''<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<ns2:repository xmlns:ns2="http://schemas.android.com/repository/android/common/02"
                xmlns:ns3="http://schemas.android.com/repository/android/generic/02">
  {license_xml}
  <localPackage path="cmdline-tools;latest" obsolete="false">
    <type-details xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                  xsi:type="ns3:genericDetailsType"/>
    <revision>
{revision_xml}
    </revision>
    <display-name>Android SDK Command-line Tools (latest)</display-name>
    <uses-license ref="android-sdk-license"/>
  </localPackage>
</ns2:repository>
''',
    encoding="utf-8",
)

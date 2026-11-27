#!/bin/bash
# يرتّب الملفات المسطحة في أماكنها الصحيحة قبل البناء
set -e
mkdir -p app/src/main/java/com/nanoos
mkdir -p app/src/main/res/mipmap-xxxhdpi
cp app-build.gradle.kts app/build.gradle.kts
cp AndroidManifest.xml app/src/main/AndroidManifest.xml
cp ./*.kt app/src/main/java/com/nanoos/
cp ic_launcher.png app/src/main/res/mipmap-xxxhdpi/ic_launcher.png

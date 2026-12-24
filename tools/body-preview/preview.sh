#!/bin/sh
# tools/body-preview/preview.sh <motion.json> <blade length in sixteenths> <out.png> <moment> <moment> ...
# Draws a body motion from three sides without starting the game. Needs the JDK and the two libraries Gradle has fetched already.
JDK="C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot/bin"
CACHE="$HOME/.gradle/caches/modules-2/files-2.1"
CP=$(cygpath -w "$(ls "$CACHE"/org.joml/joml/*/*/joml-*.jar | grep -v sources | head -1)")";"$(cygpath -w "$(ls "$CACHE"/com.google.code.gson/gson/2.11.0/*/gson-2.11.0.jar)")
OUT=build/body-preview; SRC=modules/combat/src/main/java/com/ascension/combat/client/body
mkdir -p $OUT && "$JDK/javac" -d $OUT -cp "$CP" $SRC/Stance.java $SRC/Motion.java $SRC/Skeleton.java tools/body-preview/BodyPreview.java && "$JDK/java" -Djava.awt.headless=true -cp "$OUT;$CP" com.ascension.combat.client.body.BodyPreview "$@"

#!/usr/bin/env sh
# Compiles and runs the framework-free tests with only a JDK and the JUnit console jar.
# Usage: ./run-core-tests.sh [path/to/junit-platform-console-standalone.jar]
set -e
cd "$(dirname "$0")/backend"
JAR="${1:-/usr/share/java/junit-platform-console-standalone.jar}"
OUT="$(mktemp -d)"
S=src/main/java/com/krikbuzz
javac -d "$OUT" -cp "$JAR" $S/model/*.java $S/util/*.java $S/websocket/BallStore.java \
  $S/websocket/ClientStream.java $S/websocket/BallHub.java $S/simulator/Team.java \
  $S/simulator/DeliveryOutcome.java $S/simulator/OutcomeGenerator.java $S/simulator/ScoringEngine.java \
  $S/ai/FactGuard.java $S/ai/CommentaryFallback.java $S/ai/MatchFacts.java $S/ai/MatchQuestionAnswerer.java \
  $S/ai/ModerationPolicy.java $S/ai/InningsSummarizer.java src/test/java/com/krikbuzz/core/*.java
java -jar "$JAR" execute -cp "$OUT" --scan-classpath --details=summary

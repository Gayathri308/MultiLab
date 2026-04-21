#!/bin/bash

# ===== CONFIG =====
PROJECT_DIR=~/Desktop/MultiLab
MVN="$PROJECT_DIR/.maven_temp/apache-maven-3.9.6/bin/mvn"
JAVA_HOME="$HOME/.sdkman/candidates/java/22.0.1-tem"

export JAVA_HOME
export PATH=$JAVA_HOME/bin:$PATH

#2. Fix permissions BEFORE using mvn
chmod +x $PROJECT_DIR/.maven_temp/apache-maven-3.9.6/bin/*

echo "🔧 Building project..."
cd $PROJECT_DIR || exit
$MVN clean install

sleep 2

echo "🚀 Starting Server..."
gnome-terminal -- bash -c "
cd $PROJECT_DIR;
export JAVA_HOME=$JAVA_HOME;
export PATH=\$JAVA_HOME/bin:\$PATH;
$MVN -f lab-server/pom.xml exec:java;
exec bash
"

sleep 2

echo "📡 Starting Client..."
gnome-terminal -- bash -c "
cd $PROJECT_DIR;
export JAVA_HOME=$JAVA_HOME;
export PATH=\$JAVA_HOME/bin:\$PATH;
$MVN -f lab-client/pom.xml exec:java;
exec bash
"

sleep 2

echo "🖥️ Starting Admin UI..."
gnome-terminal -- bash -c "
cd $PROJECT_DIR;
export JAVA_HOME=$JAVA_HOME;
export PATH=\$JAVA_HOME/bin:\$PATH;
$MVN -f lab-admin/pom.xml javafx:run;
exec bash
"

echo "✅ All services started!"

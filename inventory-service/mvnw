#!/bin/sh
# ----------------------------------------------------------------------------
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements. See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership. The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License. You may obtain a copy of the License at
#
#    https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied. See the License for the
# specific language governing permissions and limitations
# under the License.
# ----------------------------------------------------------------------------

# Determine the project base dir (where .mvn lives)
EXEC_DIR="$(pwd)"
WDIR="$EXEC_DIR"
while [ "$WDIR" != "/" ] && [ ! -d "$WDIR/.mvn" ]; do
    WDIR="$(dirname "$WDIR")"
done

if [ -d "$WDIR/.mvn" ]; then
    MAVEN_PROJECTBASEDIR="$WDIR"
else
    MAVEN_PROJECTBASEDIR="$EXEC_DIR"
fi

WRAPPER_JAR="$MAVEN_PROJECTBASEDIR/.mvn/wrapper/maven-wrapper.jar"
WRAPPER_PROPERTIES="$MAVEN_PROJECTBASEDIR/.mvn/wrapper/maven-wrapper.properties"

if [ ! -f "$WRAPPER_JAR" ]; then
    DOWNLOAD_URL=$(grep '^wrapperUrl' "$WRAPPER_PROPERTIES" | cut -d'=' -f2)
    if [ -z "$DOWNLOAD_URL" ]; then
        DOWNLOAD_URL="https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/3.3.2/maven-wrapper-3.3.2.jar"
    fi
    echo "Downloading Maven Wrapper from: $DOWNLOAD_URL"
    curl -o "$WRAPPER_JAR" "$DOWNLOAD_URL" || wget -O "$WRAPPER_JAR" "$DOWNLOAD_URL"
fi

exec "$JAVA_HOME/bin/java" \
    $MAVEN_OPTS \
    -classpath "$WRAPPER_JAR" \
    "-Dmaven.multiModuleProjectDirectory=$MAVEN_PROJECTBASEDIR" \
    org.apache.maven.wrapper.MavenWrapperMain "$@"

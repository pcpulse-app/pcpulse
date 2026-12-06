#!/bin/bash
# The real packet code against the real internet: an allowed name resolves, a blocked name is
# NXDOMAIN, a dead resolver is skipped, and a total upstream failure answers SERVFAIL.
set -e
export JAVA_HOME=${JAVA_HOME:-$HOME/build/jdk17}
export PATH=$JAVA_HOME/bin:$PATH
cd "$(dirname "$0")/.."
rm -rf /tmp/mblocker-realdns && mkdir -p /tmp/mblocker-realdns
javac -encoding UTF-8 -nowarn -d /tmp/mblocker-realdns \
    src/com/mdibrahim/mblocker/BlockList.java src/com/mdibrahim/mblocker/DnsFilter.java \
    src/com/mdibrahim/mblocker/TunnelPump.java src/com/mdibrahim/mblocker/UpstreamResolver.java \
    test/RealDns.java
java -cp /tmp/mblocker-realdns RealDns

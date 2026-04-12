#!/bin/bash

# Utility functions for network.sh

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

# Print functions
println() {
  echo -e "$1"
}

errorln() {
  println "${RED}✖ $1${NC}"
}

successln() {
  println "${GREEN}✓ $1${NC}"
}

infoln() {
  println "${YELLOW}ℹ $1${NC}"
}

warnln() {
  println "${YELLOW}⚠ $1${NC}"
}

# Print help
printHelp() {
  println "Usage:"
  println "  network.sh <command> [flags]"
  println ""
  println "Commands:"
  println "  up              Start the network"
  println "  down            Stop the network"
  println "  createChannel   Create channel and deploy chaincode"
  println "  enrollAdmin     Enroll admin user"
  println "  registerUser    Register and enroll application user"
  println ""
  println "Flags:"
  println "  -c <channel>    Channel name (default: dics-video-integrity)"
  println "  -ca             Use Certificate Authority"
  println "  -s <database>   State database (couchdb or leveldb)"
  println "  -verbose        Verbose output"
}


#!/bin/bash

# Hyperledger Fabric Network Setup Script
# Based on Fabric Samples test-network

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Default values
CHANNEL_NAME="dics-video-integrity"
CC_NAME="merkle-integrity"
CC_SRC_PATH="../chaincode/merkle-integrity"
CC_RUNTIME_LANGUAGE="go"
CC_VERSION="1.0"
CC_SEQUENCE="1"
CC_INIT_FCN="NA"
CC_END_POLICY="NA"
CC_COLL_CONFIG="NA"
DELAY="3"
MAX_RETRY="5"
VERBOSE="false"

# Import helper functions
. scripts/utils.sh

# Parse command line args
while [[ $# -ge 1 ]] ; do
  key="$1"
  case $key in
  -h )
    printHelp
    exit 0
    ;;
  -c )
    CHANNEL_NAME="$2"
    shift
    ;;
  -ca )
    CERTIFICATE_AUTHORITY=true
    ;;
  -r )
    MAX_RETRY="$2"
    shift
    ;;
  -d )
    DELAY="$2"
    shift
    ;;
  -s )
    DATABASE="$2"
    shift
    ;;
  -ccl )
    CC_RUNTIME_LANGUAGE="$2"
    shift
    ;;
  -verbose )
    VERBOSE="true"
    shift
    ;;
  * )
    errorln "Unknown flag: $key"
    printHelp
    exit 1
    ;;
  esac
  shift
done

# Check if test-network directory exists (from Fabric samples)
if [ ! -d "../test-network" ]; then
  errorln "Fabric test-network not found. Please install Fabric samples first."
  errorln "Run: curl -sSL https://bit.ly/2ysbOFE | bash -s -- 2.5.0 1.5.0"
  exit 1
fi

# Use test-network scripts
cd ../test-network

# Create channel
if [ "$1" == "createChannel" ]; then
  ./network.sh up createChannel -ca -s couchdb
  ./network.sh deployCC -ccn $CC_NAME -ccp $CC_SRC_PATH -ccl $CC_RUNTIME_LANGUAGE
  successln "Network started and chaincode deployed"
  exit 0
fi

# Start network
if [ "$1" == "up" ]; then
  ./network.sh up
  exit 0
fi

# Stop network
if [ "$1" == "down" ]; then
  ./network.sh down
  exit 0
fi

# Enroll admin
if [ "$1" == "enrollAdmin" ]; then
  ./network.sh deployCC -ccn $CC_NAME -ccp $CC_SRC_PATH -ccl $CC_RUNTIME_LANGUAGE
  # Enroll admin using CA
  export FABRIC_CA_CLIENT_HOME=${PWD}/../fabric-ca/org1
  fabric-ca-client enroll -u https://admin:adminpw@localhost:7054 --caname ca-org1 --tls.certfiles ${PWD}/organizations/fabric-ca/org1/tls-cert.pem
  successln "Admin enrolled"
  exit 0
fi

# Register user
if [ "$1" == "registerUser" ] && [ -n "$2" ]; then
  USER_NAME="$2"
  export FABRIC_CA_CLIENT_HOME=${PWD}/../fabric-ca/org1
  fabric-ca-client register --caname ca-org1 --id.name $USER_NAME --id.secret $USER_NAME --id.type client --tls.certfiles ${PWD}/organizations/fabric-ca/org1/tls-cert.pem
  fabric-ca-client enroll -u https://$USER_NAME:$USER_NAME@localhost:7054 --caname ca-org1 -M ${PWD}/../fabric-network/wallet/$USER_NAME --tls.certfiles ${PWD}/organizations/fabric-ca/org1/tls-cert.pem
  successln "User $USER_NAME registered and enrolled"
  exit 0
fi

errorln "Unknown command: $1"
printHelp
exit 1


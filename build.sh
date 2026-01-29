#!/bin/bash
# ============================================
# REMote Build & Install Script
# ============================================
#
# Verwendung:
#   ./build.sh wear-build              # Nur bauen
#   ./build.sh wear-install            # Bauen + installieren
#   ./build.sh wear-install <DEVICE>   # Auf spezifisches Gerät
#   ./build.sh phone-install <DEVICE>  # Auf spezifisches Gerät
#   ./build.sh export                  # CSV-Daten holen
#   ./build.sh devices                 # Geräte anzeigen
#
# Beispiele:
#   ./build.sh wear-install 10.139.39.85:5555
#   ./build.sh phone-install R5CWA1MD6XJ

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
WEAR_DIR="$SCRIPT_DIR/wear"
PHONE_DIR="$SCRIPT_DIR/phone"

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m'

print_status() { echo -e "${GREEN}▶ $1${NC}"; }
print_error() { echo -e "${RED}✗ $1${NC}"; }
print_warn() { echo -e "${YELLOW}⚠ $1${NC}"; }

# Gerät auswählen
get_device_flag() {
    if [ -n "$1" ]; then
        echo "-s $1"
    else
        echo ""
    fi
}

build_wear() {
    print_status "Baue Watch-App..."
    cd "$WEAR_DIR"
    ./gradlew assembleDebug --quiet
    echo -e "${GREEN}✓ Watch-App gebaut${NC}"
}

install_wear() {
    local device_flag=$(get_device_flag "$1")
    print_status "Installiere Watch-App... ${1:-"(erstes Gerät)"}"
    cd "$WEAR_DIR"
    adb $device_flag install -r app/build/outputs/apk/debug/app-debug.apk
    echo -e "${GREEN}✓ Watch-App installiert${NC}"
}

build_phone() {
    print_status "Baue Phone-App..."
    cd "$PHONE_DIR"
    ./gradlew assembleDebug --quiet
    echo -e "${GREEN}✓ Phone-App gebaut${NC}"
}

install_phone() {
    local device_flag=$(get_device_flag "$1")
    print_status "Installiere Phone-App... ${1:-"(erstes Gerät)"}"
    cd "$PHONE_DIR"
    adb $device_flag install -r app/build/outputs/apk/debug/app-debug.apk
    echo -e "${GREEN}✓ Phone-App installiert${NC}"
}

export_csv() {
    local device_flag=$(get_device_flag "$1")
    print_status "Exportiere CSV..."
    mkdir -p "$SCRIPT_DIR/data"
    adb $device_flag pull /data/data/com.remote.app/files/ "$SCRIPT_DIR/data/" 2>/dev/null || print_warn "Keine Dateien gefunden"
    echo -e "${GREEN}✓ Export: $SCRIPT_DIR/data/${NC}"
}

show_devices() {
    echo "Verbundene Geräte:"
    adb devices -l
    echo ""
    echo "Tipp: Nutze die ID für gezielte Installation:"
    echo "  ./build.sh wear-install <WATCH-IP:PORT>"
    echo "  ./build.sh phone-install <PHONE-SERIAL>"
}

show_help() {
    echo "REMote Build Script"
    echo ""
    echo "Verwendung: ./build.sh <BEFEHL> [GERÄT]"
    echo ""
    echo "Befehle:"
    echo "  wear-build               Watch-App bauen"
    echo "  wear-install [GERÄT]     Watch-App bauen + installieren"
    echo "  wear-push [GERÄT]        Watch-App nur installieren (ohne build)"
    echo "  phone-build              Phone-App bauen"
    echo "  phone-install [GERÄT]    Phone-App bauen + installieren"
    echo "  phone-push [GERÄT]       Phone-App nur installieren (ohne build)"
    echo "  export [GERÄT]           CSV-Daten vom Phone holen"
    echo "  devices                  Verbundene Geräte anzeigen"
    echo ""
    echo "Beispiele:"
    echo "  ./build.sh devices"
    echo "  ./build.sh phone-install R5CWA1MD6XJ"
    echo "  ./build.sh wear-install 10.139.39.85:5555"
    echo "  ./build.sh export R5CWA1MD6XJ"
}

case "${1:-help}" in
    wear-build)     build_wear ;;
    wear-install)   build_wear && install_wear "$2" ;;
    wear-push)      install_wear "$2" ;;
    phone-build)    build_phone ;;
    phone-install)  build_phone && install_phone "$2" ;;
    phone-push)     install_phone "$2" ;;
    export)         export_csv "$2" ;;
    devices)        show_devices ;;
    *)              show_help ;;
esac

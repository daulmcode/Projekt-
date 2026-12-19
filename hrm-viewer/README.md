# HRM Viewer (Android)

Android-App zum Auslesen des COROS HRM-Bands (und jedes anderen standardkonformen
Bluetooth-LE-Herzfrequenz-Sensors) per Smartphone.

## Funktionen

- **Live-Herzfrequenz**: großer BPM-Wert in Echtzeit
- **HRV**: RMSSD über die letzten 120 RR-Intervalle
- **CSV-Aufzeichnung**: Zeitstempel, BPM, RR-Intervalle, RMSSD – Dateien liegen im
  **Downloads-Ordner** des Handys im Unterordner `HRM Viewer`
  (`Download/HRM Viewer/hrm_<Datum_Uhrzeit>.csv`), am PC per USB unter
  `Interner Speicher → Download → HRM Viewer`

## Bauen & Installieren

1. Repository klonen und den Ordner `hrm-viewer` in **Android Studio** öffnen
   (File → Open). Fehlende Gradle-Wraper-Dateien erstellt Studio auf Nachfrage
   automatisch, oder einmal `gradle wrapper --gradle-version 8.7` ausführen.
2. Handy per USB verbinden, USB-Debugging aktivieren, App starten (Run ▶).
   Emulatoren können kein Bluetooth – zum Testen ist ein echtes Handy nötig.
3. In der App **Scannen & verbinden** tippen, das COROS HRM-Band am Arm tragen
   (grüne LEDs blinken = Kopplungsmodus) und in der Liste auswählen.

## Benötigte Berechtigungen

- Android 12+: Bluetooth-Geräte suchen & koppeln (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`)
- Android 11 und älter: Standort (`ACCESS_FINE_LOCATION`, nur für den BLE-Scan)

## Technisches

- BLE Heart-Rate-Service `0x180D`, Characteristic `0x2A37`
- Flags-Byte parsing: 8/16-Bit-Herzfrequenz, optionale RR-Intervalle (Flag 0x10)
- Das COROS HRM-Band unterstützt kein ANT+; die App nutzt ausschließlich Bluetooth LE

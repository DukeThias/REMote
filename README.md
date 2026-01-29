# REMote - Sleep Phase Detection for Smart Waking

An intelligent alarm system that detects REM sleep phases using Samsung Galaxy Watch sensors and wakes you at the optimal moment.

## 🎯 Goal

Wake up refreshed by detecting the lightest sleep phase (REM) within your desired wake window, rather than being jarred awake from deep sleep.

## 📱 Components

### Watch App (`/wear`)
- Runs on Samsung Galaxy Watch (WearOS)
- Collects heart rate and accelerometer data
- Sends data to phone every 2 seconds

### Phone App (`/phone`)
- Receives sensor data from watch
- Stores data in CSV for ML training
- (Future: triggers alarm at optimal time)

## 🛠️ Building

### Prerequisites
- Android SDK
- ADB
- Connected Galaxy Watch + Android Phone

### Commands

```bash
# Show connected devices
./build.sh devices

# Build and install watch app
./build.sh wear-install <WATCH-IP:PORT>

# Build and install phone app
./build.sh phone-install <PHONE-SERIAL>

# Export collected data
./build.sh export <PHONE-SERIAL>
```

### First Time Setup

1. Enable Developer Options on watch
2. Enable ADB over WiFi on watch
3. Connect: `adb connect <WATCH-IP>:<PORT>`
4. On watch: Settings → Apps → REMote → Battery → **Unrestricted**
5. On watch: Settings → Apps → REMote → Permissions → Body Sensors → **Always allow**

## 📊 Data Format

CSV columns:
| Column | Description |
|--------|-------------|
| `timestamp` | Unix timestamp (ms) |
| `hr` | Heart rate (BPM) |
| `accel_samples` | Number of accelerometer samples |
| `accel_mean` | Mean acceleration (m/s²) |
| `accel_std` | Standard deviation (movement indicator) |
| `accel_min/max` | Min/max acceleration |
| `accel_x/y/z` | Raw accelerometer values |

## 🧠 ML Architecture (Planned)

- **Model**: CNN-LSTM Hybrid
- **Input**: 30-second windows of HR + accelerometer stats
- **Output**: Sleep phase classification (Wake, N1, N2, N3, REM)

See [ROADMAP.md](ROADMAP.md) for detailed plans.

## 📄 License

MIT

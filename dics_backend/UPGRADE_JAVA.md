# ⚠️ Java Upgrade Required

Your code uses **Spring Boot 3.x** which requires **Java 17 or higher**.

You currently have **Java 11**, which is too old.

---

## Quick Fix: Install Java 17

### Option 1: Using Chocolatey (Easiest)

```powershell
# Run PowerShell as Administrator
choco install temurin17 -y
```

After installation, **restart your terminal** and verify:
```powershell
java -version
# Should show: openjdk version "17.x.x"
```

### Option 2: Manual Installation

1. **Download Java 17:**
   - Go to: https://adoptium.net/
   - Select: **Temurin 17 (LTS)**
   - Download Windows x64 installer

2. **Install:**
   - Run the installer
   - Use default settings
   - ✅ Make sure "Set JAVA_HOME" is checked

3. **Verify:**
   ```powershell
   java -version
   # Should show: openjdk version "17.x.x"
   ```

4. **If it still shows Java 11:**
   - Check your PATH environment variable
   - Java 17 should be before Java 11 in PATH
   - Or set JAVA_HOME to Java 17 installation directory

---

## After Installing Java 17

1. **Close all terminal windows**
2. **Open a new terminal**
3. **Verify Java version:**
   ```powershell
   java -version
   ```
4. **Run the startup script:**
   ```powershell
   cd D:\SIH_Hackathon_Model\CCTV\dics_backend
   .\start_all_services.bat
   ```

---

## Why Java 17?

- **Spring Boot 3.x** requires Java 17 minimum
- Your code uses `jakarta.*` packages (Spring Boot 3.x feature)
- Java 17 is an LTS (Long Term Support) version
- Java 11 is too old for Spring Boot 3.x

---

## Alternative: Use Java 21 (Latest LTS)

If you want the latest:
```powershell
choco install temurin21 -y
```

Then update `pom.xml`:
```xml
<java.version>21</java.version>
<maven.compiler.source>21</maven.compiler.source>
<maven.compiler.target>21</maven.compiler.target>
```

---

## Troubleshooting

### "Still shows Java 11 after installation"

1. Check PATH:
   ```powershell
   $env:PATH -split ';' | Select-String -Pattern 'java|jdk'
   ```

2. Set JAVA_HOME manually:
   ```powershell
   # Find Java 17 installation (usually in Program Files)
   $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.x.x-hotspot"
   $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
   ```

3. Restart terminal and try again

### "Maven still uses Java 11"

Check Maven's Java version:
```powershell
mvn -version
```

If it shows Java 11, set JAVA_HOME before running Maven:
```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.x.x-hotspot"
mvn spring-boot:run
```

---

**Once Java 17 is installed, the build should work!** ✅


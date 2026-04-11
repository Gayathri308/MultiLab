# MultiLab System - Unified Runner Script
# This script builds the project and launches the Server, Admin, and Client terminals.

# 1. Configuration & JDK Check
$env:JAVA_HOME = "C:\Program Files\Java\jdk-22"
if (!(Test-Path $env:JAVA_HOME)) {
    Write-Host "[ERROR] Java JDK 22 not found at $env:JAVA_HOME" -ForegroundColor Red
    Write-Host "[INFO] Please update the path in this script if your JDK is installed elsewhere." -ForegroundColor Yellow
    exit
}

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "   MultiLab System Launcher             " -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan

# 2. Check for Maven (Installed via build.ps1)
$extractDir = "$PWD\.maven_temp"
if (!(Test-Path $extractDir)) {
    Write-Host "[INFO] Maven not found. Running initial setup (build.ps1)..." -ForegroundColor Yellow
    .\build.ps1
}

$mvnFile = Get-ChildItem -Path $extractDir -Filter "mvn.cmd" -Recurse | Select-Object -ExpandProperty FullName

if (!$mvnFile) {
    Write-Host "[ERROR] Could not find Maven executable in .maven_temp." -ForegroundColor Red
    exit
}

# 3. Build Project (Required to ensure lab-common is installed)
Write-Host "[INFO] Building modules and installing lab-common..." -ForegroundColor Cyan
& $mvnFile clean install -DskipTests -q

if ($LASTEXITCODE -ne 0) {
    Write-Host "[ERROR] Build failed. Please check the logs." -ForegroundColor Red
    exit
}

# 4. Launch Terminals
Write-Host "[INFO] Launching 4 terminals..." -ForegroundColor Green

# Use a common environment setup for all windows
$envSetup = "`$env:JAVA_HOME = '$env:JAVA_HOME'; `$mvnFile = '$mvnFile';"

# Terminal 1: Lab Server
Write-Host " -> Starting Lab Server..." -ForegroundColor White
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$PWD'; $envSetup Write-Host '--- LAB SERVER ---' -ForegroundColor Cyan; & `$mvnFile exec:java -pl lab-server" -WindowStyle Normal

# Wait for server to start before launching clients
Start-Sleep -Seconds 4

# Terminal 2: Lab Client (Instance 1)
Write-Host " -> Starting Lab Client 1..." -ForegroundColor White
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$PWD'; $envSetup Write-Host '--- LAB CLIENT 1 ---' -ForegroundColor Green; & `$mvnFile exec:java -pl lab-client" -WindowStyle Normal

# Terminal 3: Lab Client (Instance 2)
Write-Host " -> Starting Lab Client 2..." -ForegroundColor White
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$PWD'; $envSetup Write-Host '--- LAB CLIENT 2 ---' -ForegroundColor Green; & `$mvnFile exec:java -pl lab-client" -WindowStyle Normal

# Terminal 4: Admin Dashboard
Write-Host " -> Starting Admin Dashboard..." -ForegroundColor White
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$PWD'; $envSetup Write-Host '--- ADMIN DASHBOARD ---' -ForegroundColor Magenta; & `$mvnFile javafx:run -pl lab-admin" -WindowStyle Normal

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "[SUCCESS] All terminals are running!" -ForegroundColor Green
Write-Host "You can now monitor the lab from the Admin Dashboard." -ForegroundColor White
Write-Host "========================================" -ForegroundColor Cyan

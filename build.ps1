# 1. Configuration
$url = "https://archive.apache.org/dist/maven/maven-3/3.9.6/binaries/apache-maven-3.9.6-bin.zip"
$zipPath = "$PWD\maven.zip"
$extractDir = "$PWD\.maven_temp"

# 2. Set JAVA_HOME (Forcing the correct path)
$env:JAVA_HOME = "C:\Program Files\Java\jdk-22"
Write-Host "[SUCCESS] JAVA_HOME set to: $env:JAVA_HOME"

# 3. Download
if (!(Test-Path $zipPath)) {
    Write-Host "[INFO] Downloading Maven from archive..."
    Try {
        Invoke-WebRequest -Uri $url -OutFile $zipPath -UserAgent "Mozilla/5.0"
    } Catch {
        Write-Host "[ERROR] Download failed. Please check internet connection."
        exit
    }
}

# 4. Extract
if (!(Test-Path $extractDir)) {
    Write-Host "[INFO] Extracting Maven..."
    Expand-Archive -Path $zipPath -DestinationPath $extractDir -Force
}

# 5. Find the mvn.cmd file
$mvnFile = Get-ChildItem -Path $extractDir -Filter "mvn.cmd" -Recurse | Select-Object -ExpandProperty FullName

if (!$mvnFile) {
    Write-Host "[ERROR] Could not find Maven executable."
    exit
}

# 6. Execute Build
Write-Host "[INFO] STARTING BUILD..."
& $mvnFile clean install

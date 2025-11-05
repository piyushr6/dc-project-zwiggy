# Distributed Food Delivery Platform - Build and Run Script

Write-Host "=== Distributed Food Delivery Platform ===" -ForegroundColor Cyan
Write-Host ""

# Check if Java is installed
Write-Host "Checking Java installation..." -ForegroundColor Yellow
try {
    $javaVersion = java -version 2>&1 | Select-String "version"
    Write-Host "Java found: $javaVersion" -ForegroundColor Green
} catch {
    Write-Host "Java not found. Please install Java 17 or higher." -ForegroundColor Red
    exit 1
}

# Create output directory
Write-Host ""
Write-Host "Creating output directory..." -ForegroundColor Yellow
if (Test-Path "out") {
    Remove-Item -Recurse -Force "out"
}
New-Item -ItemType Directory -Force -Path "out" | Out-Null
Write-Host "Output directory created" -ForegroundColor Green

# Download JSON library
Write-Host ""
Write-Host "Downloading JSON library..." -ForegroundColor Yellow
$jsonUrl = "https://repo1.maven.org/maven2/org/json/json/20230227/json-20230227.jar"
$jsonPath = "lib/json-20230227.jar"

if (-not (Test-Path "lib")) {
    New-Item -ItemType Directory -Force -Path "lib" | Out-Null
}

if (-not (Test-Path $jsonPath)) {
    try {
        Invoke-WebRequest -Uri $jsonUrl -OutFile $jsonPath
        Write-Host "JSON library downloaded" -ForegroundColor Green
    } catch {
        Write-Host "Failed to download JSON library" -ForegroundColor Red
        Write-Host "Please download manually from: $jsonUrl" -ForegroundColor Yellow
        exit 1
    }
} else {
    Write-Host "JSON library already exists" -ForegroundColor Green
}

# Compile Java files
Write-Host ""
Write-Host "Compiling Java files..." -ForegroundColor Yellow
$javaFiles = Get-ChildItem -Filter *.java | ForEach-Object { $_.Name }
$classpath = "$jsonPath"

try {
    javac -cp $classpath -d out $javaFiles
    Write-Host "Compilation successful" -ForegroundColor Green
} catch {
    Write-Host "Compilation failed" -ForegroundColor Red
    exit 1
}

# Run the application
Write-Host ""
Write-Host "Starting Distributed System..." -ForegroundColor Yellow
Write-Host "----------------------------------------" -ForegroundColor Cyan
Write-Host ""

try {
    java -cp "out;$classpath" backend.Main
} catch {
    Write-Host ""
    Write-Host "Application crashed" -ForegroundColor Red
    exit 1
}
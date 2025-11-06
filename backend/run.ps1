# ======================================================# 🚀 Distributed Food Delivery Platform - Build & Run# Location: zwiggy/backend/run.ps1# ======================================================

Write-Host "`nDistributed Food Delivery Platform`n" -ForegroundColor Cyan

# Check Java installation
Write-Host "Checking Java installation..." -ForegroundColor Yellow
$javaVersion = java -version 2>&1 | Select-String "version"
if ($LASTEXITCODE -ne 0) {
   Write-Host "Java not found. Please install Java 17 or higher." -ForegroundColor Red
   exit 1
}
Write-Host "Java found: $javaVersion" -ForegroundColor Green

# Define Project Root (zwiggy/)
# Since the script is in 'zwiggy/backend/', the root is the parent directory.
$projectRoot = (Get-Item .).Parent.FullName
Write-Host "Project Root set to: $projectRoot" -ForegroundColor DarkGray

# Prepare directories in the Project Root (zwiggy/out, zwiggy/lib)
Write-Host "`nPreparing build directories in '$projectRoot'..." -ForegroundColor Yellow
Set-Location $projectRoot

if (Test-Path "out") {
   Remove-Item -Recurse -Force "out"
}
New-Item -ItemType Directory -Force -Path "out" | Out-Null

if (-not (Test-Path "lib")) {
   New-Item -ItemType Directory -Force -Path "lib" | Out-Null
}
Write-Host "Directories ready: out/ and lib/" -ForegroundColor Green

# Ensure JSON library
Write-Host "`nChecking JSON library..." -ForegroundColor Yellow
$jsonUrl = "https://repo1.maven.org/maven2/org/json/json/20231013/json-20231013.jar"
$jsonFile = "json-20231013.jar"
$jsonPath = "lib/$jsonFile"
$libPath = (Join-Path $projectRoot "lib")

if (-not (Test-Path $jsonPath)) {
   Write-Host "Downloading org.json..." -ForegroundColor Yellow
   Invoke-WebRequest -Uri $jsonUrl -OutFile (Join-Path $libPath $jsonFile) -UseBasicParsing
    
   if ($LASTEXITCODE -ne 0) {
      Write-Host "Failed to download org.json library" -ForegroundColor Red
      Write-Host "Please download manually from: $jsonUrl and place in $libPath" -ForegroundColor Yellow
      exit 1
   }
   Write-Host "org.json downloaded" -ForegroundColor Green
}
else {
   Write-Host "org.json already exists" -ForegroundColor Green
}

# Compile Java files
Write-Host "`nCompiling Java files..." -ForegroundColor Yellow

# Classpath using variable for cleaner syntax in the command
$classpathCompiler = ".;lib/$jsonFile"

# Find ALL Java files recursively within the 'backend' folder
$javaFiles = Get-ChildItem -Recurse -Path "backend" -Filter *.java | ForEach-Object { $_.FullName }

# Compile.
javac -cp $classpathCompiler -d out $javaFiles

if ($LASTEXITCODE -ne 0) {
   Write-Host "Compilation failed" -ForegroundColor Red
   exit 1
}
Write-Host "Compilation successful" -ForegroundColor Green

# Run system
Write-Host "`nStarting Distributed System..." -ForegroundColor Yellow
Write-Host "----------------------------------------" -ForegroundColor Cyan

# Reworked Classpath for Runtime: Separating components without quotes for robustness
# Note: Windows path separator for Java classpath is ';'
$runtimeClasspath = "out;lib/$jsonFile"

# Run the Main class from the 'backend' package
java -cp $runtimeClasspath backend.Main
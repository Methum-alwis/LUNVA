<#
.SYNOPSIS
    Interactive local credential rotation helper for LUNVA Fashion Platform.
.DESCRIPTION
    Safely rotates your local MySQL root@localhost password and/or the seeded
    BCrypt-hashed staff accounts (admin@lunva.lk, cashier@lunva.lk) without
    ever echoing passwords to the terminal, writing them to Git, or breaking
    the Spring Boot application.
.NOTES
    Run locally in PowerShell from the repository root:
        .\scripts\rotate-local-secrets.ps1
#>

[CmdletBinding()]
param(
    [string]$MysqlExe = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe",
    [string]$DbHost   = "127.0.0.1",
    [int]$DbPort      = 3306,
    [string]$DbUser   = "root",
    [string]$JarPath  = "backend\target\lunva-fashion-platform-1.0.0.jar"
)

if (-not (Test-Path $JarPath) -and (Test-Path "target\lunva-fashion-platform-1.0.0.jar")) {
    $JarPath = "target\lunva-fashion-platform-1.0.0.jar"
}

$ErrorActionPreference = "Stop"

function Read-PlainSecret([string]$Prompt) {
    $sec = Read-Host -Prompt $Prompt -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
}

function Read-ConfirmedSecret([string]$Label) {
    $p1 = Read-PlainSecret "Enter NEW $Label (input hidden)"
    $p2 = Read-PlainSecret "Confirm NEW $Label (input hidden)"
    if ([string]::IsNullOrWhiteSpace($p1)) { throw "$Label cannot be blank." }
    if ($p1 -cne $p2) { throw "$Label entries did not match. Aborting without changes." }
    return $p1
}

Write-Host "`n============================================================" -ForegroundColor Cyan
Write-Host "  LUNVA Local Secret Rotation Helper (Zero-Echo / No-Git)" -ForegroundColor Cyan
Write-Host "============================================================`n" -ForegroundColor Cyan

# --- STEP 1: OPTIONAL MYSQL ROOT PASSWORD ROTATION ---
$rotateDb = Read-Host "Rotate local MySQL '$DbUser@localhost' password now? (Y/N)"
$activeDbPassword = $null

if ($rotateDb -match '^[Yy]') {
    if (-not (Test-Path $MysqlExe)) {
        throw "mysql.exe not found at '$MysqlExe'. Pass -MysqlExe '<path-to-mysql.exe>'."
    }

    $currentDbPwd = Read-PlainSecret "Enter CURRENT MySQL '$DbUser' password (input hidden)"
    $newDbPwd     = Read-ConfirmedSecret "MySQL '$DbUser@localhost' password (min 12 chars recommended)"

    if ($newDbPwd.Length -lt 10) {
        throw "New MySQL password must be at least 10 characters."
    }
    if ($newDbPwd -match "['\\`"]") {
        throw "Avoid single quotes, double quotes, or backslashes in the MySQL password for clean shell/SQL escaping."
    }

    $env:MYSQL_PWD = $currentDbPwd
    try {
        # Verify current password works before altering
        & $MysqlExe -u $DbUser -h $DbHost -P $DbPort --protocol=tcp -e "SELECT 1;" | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "Could not authenticate to MySQL with the current password." }

        $sql = "ALTER USER '$DbUser'@'localhost' IDENTIFIED BY '$newDbPwd'; FLUSH PRIVILEGES;"
        & $MysqlExe -u $DbUser -h $DbHost -P $DbPort --protocol=tcp -e $sql | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "MySQL ALTER USER failed." }
    } finally {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }

    # Verify the new password works immediately
    $env:MYSQL_PWD = $newDbPwd
    try {
        & $MysqlExe -u $DbUser -h $DbHost -P $DbPort --protocol=tcp -e "SELECT 'MYSQL_ROTATION_OK' AS status;" | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "Verification with new MySQL password failed." }
    } finally {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }

    $activeDbPassword = $newDbPwd
    Write-Host "[OK] MySQL '$DbUser@localhost' password rotated and verified." -ForegroundColor Green

    $persistUserEnv = Read-Host "Save DB_PASSWORD to your Windows User environment variable so Spring Boot picks it up automatically? (Y/N)"
    if ($persistUserEnv -match '^[Yy]') {
        [Environment]::SetEnvironmentVariable("DB_PASSWORD", $newDbPwd, "User")
        $env:DB_PASSWORD = $newDbPwd
        Write-Host "[OK] Saved DB_PASSWORD to Windows User environment (never stored in Git)." -ForegroundColor Green
    } else {
        $env:DB_PASSWORD = $newDbPwd
        Write-Host "[INFO] Set DB_PASSWORD for this PowerShell session only." -ForegroundColor Yellow
    }
}

# --- STEP 2: OPTIONAL STAFF ACCOUNT BCRYPT PASSWORD ROTATION ---
$rotateStaff = Read-Host "`nRotate seeded BCrypt passwords for admin@lunva.lk & cashier@lunva.lk now? (Y/N)"
if ($rotateStaff -match '^[Yy]') {
    if (-not (Test-Path $JarPath)) {
        Write-Host "[INFO] JAR not found at $JarPath — building with Maven..." -ForegroundColor Yellow
        if (Test-Path "backend\pom.xml") { mvn -f backend\pom.xml -q package -DskipTests } else { mvn -q package -DskipTests }
        if ($LASTEXITCODE -ne 0) { throw "Maven package failed." }
    }

    if (-not $activeDbPassword) {
        if ($env:DB_PASSWORD) {
            $activeDbPassword = $env:DB_PASSWORD
        } else {
            $activeDbPassword = Read-PlainSecret "Enter MySQL '$DbUser' password for Spring Boot DB connection (input hidden)"
        }
    }

    Write-Host "`nPassword Policy: >= 12 chars, upper + lower + digit + symbol (!@#^*()-_=+[]{}.,:?~), must differ for admin & cashier." -ForegroundColor Gray
    $newAdminPwd   = Read-ConfirmedSecret "admin@lunva.lk password"
    $newCashierPwd = Read-ConfirmedSecret "cashier@lunva.lk password"

    $env:DB_PASSWORD            = $activeDbPassword
    $env:LUNVA_ADMIN_PASSWORD   = $newAdminPwd
    $env:LUNVA_CASHIER_PASSWORD = $newCashierPwd

    try {
        Write-Host "`nRunning one-shot BCrypt StaffPasswordRotationRunner..." -ForegroundColor Cyan
        java -jar $JarPath --spring.main.web-application-type=none --lunva.rotate-staff-passwords=true
        if ($LASTEXITCODE -ne 0) {
            throw "Staff password rotation exited with code $LASTEXITCODE. Review message above; no passwords were changed."
        }
        Write-Host "[OK] admin@lunva.lk and cashier@lunva.lk rotated and stored as BCrypt hashes." -ForegroundColor Green
    } finally {
        Remove-Item Env:LUNVA_ADMIN_PASSWORD   -ErrorAction SilentlyContinue
        Remove-Item Env:LUNVA_CASHIER_PASSWORD -ErrorAction SilentlyContinue
    }
}

Write-Host "`nDone. Start LUNVA normally with:" -ForegroundColor Cyan
Write-Host '  java -jar target\lunva-fashion-platform-1.0.0.jar' -ForegroundColor White
Write-Host "(Ensure DB_PASSWORD is set in your environment; never commit .env or secrets.)`n" -ForegroundColor Gray

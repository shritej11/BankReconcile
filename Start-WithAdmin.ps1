# Start the local Spring application with an initial administrator supplied privately.
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
    throw 'Stop the backend on port 8080 before starting it with an initial admin.'
}
$username = (Read-Host 'Choose an unused admin username').Trim()
if ($username.Length -lt 3 -or $username.Length -gt 100) {
    throw 'Use 3 to 100 characters for the username.'
}
$secret = Read-Host 'Choose a password (at least 15 characters, at most 72 bytes)' -AsSecureString
$previousUsername = $env:ADMIN_USERNAME
$previousPassword = $env:ADMIN_PASSWORD
Push-Location -LiteralPath $PSScriptRoot
try {
    $env:ADMIN_USERNAME = $username
    $env:ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
    if ([string]::IsNullOrWhiteSpace($env:ADMIN_PASSWORD) -or $env:ADMIN_PASSWORD.Length -lt 15 -or
        [Text.Encoding]::UTF8.GetByteCount($env:ADMIN_PASSWORD) -gt 72) {
        throw 'Use at least 15 characters and at most 72 UTF-8 bytes.'
    }
    Write-Host 'Starting BankReconcile. Existing usernames are skipped and their passwords stay unchanged.'
    $maven = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    $launcher = if ($maven) { $maven.Source } else { Join-Path $PSScriptRoot 'mvnw.cmd' }
    & $launcher spring-boot:run '-Dspring-boot.run.jvmArguments=-Duser.timezone=UTC'
    if ($LASTEXITCODE -ne 0) { throw 'Spring Boot could not start.' }
} finally {
    $env:ADMIN_USERNAME = $previousUsername
    $env:ADMIN_PASSWORD = $previousPassword
    $secret.Dispose()
    Pop-Location
}

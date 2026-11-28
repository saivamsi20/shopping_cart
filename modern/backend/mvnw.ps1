$ErrorActionPreference = 'Stop'

$javaExecutable = if ($env:JAVA_HOME) {
    Join-Path $env:JAVA_HOME 'bin/java.exe'
} else {
    (Get-Command java -ErrorAction SilentlyContinue).Source
}
if (-not $javaExecutable -or -not (Test-Path -LiteralPath $javaExecutable -PathType Leaf)) {
    [Console]::Error.WriteLine('A JDK is required to run Maven. Install JDK 27 and set JAVA_HOME or PATH.')
    exit 1
}

$propertiesPath = Join-Path $PSScriptRoot '.mvn/wrapper/maven-wrapper.properties'
$properties = Get-Content -Raw -LiteralPath $propertiesPath | ConvertFrom-StringData
$distributionUri = [Uri] $properties['distributionUrl']
if ($distributionUri.Scheme -ne 'https') {
    [Console]::Error.WriteLine('Maven distribution URL must use HTTPS.')
    exit 1
}

$archiveName = [IO.Path]::GetFileName($distributionUri.AbsolutePath)
$distributionName = $archiveName -replace '-bin\.zip$', ''
$mavenUserHome = if ($env:MAVEN_USER_HOME) { $env:MAVEN_USER_HOME } else { Join-Path $HOME '.m2' }
$distributionRoot = Join-Path (Join-Path $mavenUserHome 'wrapper/dists') $distributionName
$mavenExecutable = Join-Path $distributionRoot 'bin/mvn.cmd'

if (-not (Test-Path -LiteralPath $mavenExecutable -PathType Leaf)) {
    $distributionParent = Split-Path -Parent $distributionRoot
    New-Item -ItemType Directory -Path $distributionParent -Force | Out-Null
    $lockPath = "$distributionRoot.lock"
    $lockOwned = $false
    $deadline = [DateTime]::UtcNow.AddMinutes(2)

    while (-not $lockOwned -and -not (Test-Path -LiteralPath $mavenExecutable -PathType Leaf)) {
        try {
            New-Item -ItemType Directory -Path $lockPath -ErrorAction Stop | Out-Null
            $lockOwned = $true
        }
        catch {
            if ([DateTime]::UtcNow -ge $deadline) {
                throw "Timed out waiting for Maven installation at $distributionRoot"
            }
            Start-Sleep -Seconds 1
        }
    }

    $temporaryDirectory = $null
    try {
        if (-not (Test-Path -LiteralPath $mavenExecutable -PathType Leaf)) {
            if (Test-Path -LiteralPath $distributionRoot) {
                throw "An incomplete Maven cache exists at $distributionRoot; remove that directory and retry."
            }

            $temporaryName = '.maven-wrapper-' + [Guid]::NewGuid().ToString('N')
            $temporaryDirectory = Join-Path $distributionParent $temporaryName
            New-Item -ItemType Directory -Path $temporaryDirectory | Out-Null
            $archivePath = Join-Path $temporaryDirectory $archiveName
            Invoke-WebRequest -Uri $distributionUri -OutFile $archivePath -UseBasicParsing
            Expand-Archive -LiteralPath $archivePath -DestinationPath $temporaryDirectory

            $extractedDirectory = Join-Path $temporaryDirectory $distributionName
            $extractedMaven = Join-Path $extractedDirectory 'bin/mvn.cmd'
            if (-not (Test-Path -LiteralPath $extractedMaven -PathType Leaf)) {
                throw 'The downloaded archive did not contain the expected Maven executable.'
            }
            Move-Item -LiteralPath $extractedDirectory -Destination $distributionRoot | Out-Null
        }
    }
    finally {
        if ($temporaryDirectory) {
            $safeParent = [IO.Path]::GetFullPath($distributionParent).TrimEnd([IO.Path]::DirectorySeparatorChar) + [IO.Path]::DirectorySeparatorChar
            $safeTarget = [IO.Path]::GetFullPath($temporaryDirectory)
            if ($safeTarget.StartsWith($safeParent, [StringComparison]::OrdinalIgnoreCase)) {
                Remove-Item -LiteralPath $safeTarget -Recurse -Force -ErrorAction SilentlyContinue
            }
        }
        if ($lockOwned) {
            Remove-Item -LiteralPath $lockPath -Force -ErrorAction SilentlyContinue
        }
    }
}

if (-not (Test-Path -LiteralPath $mavenExecutable -PathType Leaf)) {
    [Console]::Error.WriteLine("Maven could not be installed at $distributionRoot")
    exit 1
}

Write-Output $mavenExecutable


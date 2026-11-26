param([string]$Base = 'http://127.0.0.1:18081/railease/app')
$ErrorActionPreference = 'Stop'
if (!$env:RAILEASE_DEMO_PASSWORD) { throw 'Set RAILEASE_DEMO_PASSWORD for the seeded demo administrator.' }

function Read-Page($path, $session) {
    Invoke-WebRequest -Uri ($Base + $path) -WebSession $session
}
function Write-Form($path, $session, $page, $body, $status) {
    $token = [regex]::Match($page.Content, 'name="csrf" value="([^"]+)"').Groups[1].Value
    if (!$token) { throw 'Missing CSRF token.' }
    $body.csrf = $token
    $result = Invoke-WebRequest -Uri ($Base + $path) -WebSession $session -Method Post -Body $body `
        -MaximumRedirection 0 -SkipHttpErrorCheck -ErrorAction SilentlyContinue
    if ([int]$result.StatusCode -ne $status) { throw "$path returned $($result.StatusCode), expected $status. $($result.Content)" }
    return $result
}
function Assert-Text($page, $text) {
    if ($page.Content -notlike "*$text*") { throw "Page is missing $text." }
}

$passenger = [Microsoft.PowerShell.Commands.WebRequestSession]::new()
$admin = [Microsoft.PowerShell.Commands.WebRequestSession]::new()
$email = "smoke-$([guid]::NewGuid().ToString('N'))@railease.example"
$password = [guid]::NewGuid().ToString('N') + 'Aa1!'
$null = Write-Form '/register' $passenger (Read-Page '/register' $passenger) @{name='Smoke Passenger';email=$email;password=$password} 303
$null = Write-Form '/login' $passenger (Read-Page '/login' $passenger) @{email=$email;password=$password} 401
$inbox = Join-Path (Split-Path $PSScriptRoot -Parent) '.local/verification-inbox.log'
$line = Get-Content $inbox | Where-Object { $_.StartsWith($email + [char]9) } | Select-Object -Last 1
if (!$line) { throw 'The demo inbox did not receive an OTP.' }
$code = $line.Split([char]9)[1]
$wrong = if ($code -eq '000000') { '000001' } else { '000000' }
$verification = Read-Page '/verify' $passenger
Assert-Text $verification 'Verify your email'
$null = Write-Form '/verify/resend' $passenger $verification @{} 429
$null = Write-Form '/verify' $passenger $verification @{code=$wrong} 400
$outsider = [Microsoft.PowerShell.Commands.WebRequestSession]::new()
$foreignResult = Write-Form '/verify' $outsider (Read-Page '/register' $outsider) @{code=$code} 303
if ($foreignResult.Headers.Location -notlike '*/register') { throw 'The OTP was accepted from another session.' }
$verified = Write-Form '/verify' $passenger $verification @{code=$code} 303
if ($verified.Headers.Location -notlike '*/login') { throw 'OTP success did not redirect to sign-in.' }
$replay = Write-Form '/verify' $passenger $verification @{code=$code} 303
if ($replay.Headers.Location -notlike '*/register') { throw 'The same OTP could be reused.' }
$null = Write-Form '/login' $passenger (Read-Page '/login' $passenger) @{email=$email;password=$password} 303
$null = Write-Form '/admin/login' $admin (Read-Page '/admin/login' $admin) @{email='admin@railease.example';password=$env:RAILEASE_DEMO_PASSWORD} 303
$forbidden = Invoke-WebRequest -Uri "$Base/admin" -WebSession $passenger -SkipHttpErrorCheck
if ([int]$forbidden.StatusCode -ne 403) { throw 'Passenger could access the admin dashboard.' }

$search = Read-Page '/' $passenger
$stations = [regex]::Matches($search.Content, '<option value="(\d+)" selected>')
$date = [regex]::Match($search.Content, 'name="date" required min="[^"]+" value="([^"]+)"').Groups[1].Value
if ($stations.Count -ne 2 -or !$date) { throw 'Could not identify the demo search values.' }
$results = Read-Page "/?source=$($stations[0].Groups[1].Value)&destination=$($stations[1].Groups[1].Value)&date=$date" $passenger
Assert-Text $results 'Kalka Shatabdi'
$dayBefore = [DateTime]::ParseExact($date,'yyyy-MM-dd',[Globalization.CultureInfo]::InvariantCulture).AddDays(-1).ToString('yyyy-MM-dd')
$later = Read-Page "/?source=$($stations[0].Groups[1].Value)&destination=$($stations[1].Groups[1].Value)&date=$dayBefore" $passenger
Assert-Text $later 'Next departures on this route'
Assert-Text $later '<time datetime='
$schedule = [regex]::Match($results.Content, '/trip\?schedule=(\d+)').Groups[1].Value
$trip = Read-Page "/trip?schedule=$schedule" $passenger
$free = [regex]::Matches($trip.Content, 'data-seat="(\d+)"[^>]*aria-pressed="false"\s*>')
if ($free.Count -lt 3) { throw 'Fewer than three available seats.' }
$seat1 = $free[1].Groups[1].Value
$seat2 = $free[2].Groups[1].Value
$seat3 = $free[0].Groups[1].Value
$created = Write-Form '/book' $passenger $trip @{schedule=$schedule;count=2;seat1=$seat1;seat2=$seat2;name1='Aditi Rao';name2='Kabir Rao';age1=21;age2=25;gender1='FEMALE';gender2='MALE';payment='UPI'} 303
$ticketPath = ([string]$created.Headers.Location) -replace '^.*/app',''
$pnr = $ticketPath.Split('=')[1]
$ticket = Read-Page $ticketPath $passenger
Assert-Text $ticket 'Aditi Rao'
Assert-Text $ticket 'Kabir Rao'
Assert-Text $ticket '1700.00'
Assert-Text $ticket 'SUCCESS'
Assert-Text (Read-Page '/bookings' $passenger) $pnr
$null = Write-Form '/book' $passenger $trip @{schedule=$schedule;count=2;seat1=$seat3;seat2=$seat2;name1='Rollback Passenger';name2='Occupied Passenger';age1=30;age2=30;gender1='OTHER';gender2='OTHER';payment='CARD'} 409
$afterConflict = Read-Page "/trip?schedule=$schedule" $passenger
if ($afterConflict.Content -notmatch ('data-seat="' + $seat3 + '"[^>]*aria-pressed="false"\s*>')) {
    throw 'A rejected booking retained its partial seat allocation.'
}
$null = Write-Form '/cancel' $passenger $ticket @{pnr=$pnr} 303
$cancelled = Read-Page $ticketPath $passenger
Assert-Text $cancelled 'REFUNDED'
$adminTrip = Read-Page "/trip?schedule=$schedule" $admin
$customer = [regex]::Match($adminTrip.Content, "<option value=`"(\d+)`">[^<]*$email</option>").Groups[1].Value
if (!$customer) { throw 'The admin seat map is missing the passenger account.' }
$assisted = Write-Form '/book' $admin $adminTrip @{schedule=$schedule;customer=$customer;count=1;seat1=$seat1;name1='Assisted Rider';age1=20;gender1='OTHER';payment='CARD'} 303
$assistedPath = ([string]$assisted.Headers.Location) -replace '^.*/app',''
Assert-Text (Read-Page $assistedPath $passenger) 'Admin-assisted booking'
$adminTicket = Read-Page $ticketPath $admin
$null = Write-Form '/restore' $admin $adminTicket @{pnr=$pnr} 409
$assistedTicket = Read-Page $assistedPath $admin
$null = Write-Form '/cancel' $admin $assistedTicket @{pnr=$assistedPath.Split('=')[1]} 303
$null = Write-Form '/restore' $admin (Read-Page $ticketPath $admin) @{pnr=$pnr} 303
Assert-Text (Read-Page $ticketPath $admin) 'Restored by administrator'
$null = Write-Form '/cancel' $admin (Read-Page $ticketPath $admin) @{pnr=$pnr} 303
Assert-Text (Read-Page '/admin' $admin) 'Booking outcomes'
Assert-Text (Read-Page '/admin/payments' $admin) $pnr
foreach ($entity in 'users','trains','stations','routes','schedules','seats') {
    Assert-Text (Read-Page "/admin/manage?entity=$entity" $admin) "Manage $entity"
}
$stationCode = 'Q' + [guid]::NewGuid().ToString('N').Substring(0,7)
$stationsPage = Read-Page '/admin/manage?entity=stations' $admin
$null = Write-Form '/admin/manage' $admin $stationsPage @{entity='stations';id='';station_code=$stationCode;station_name='Smoke Station';city='Smoke City'} 303
$stationsPage = Read-Page '/admin/manage?entity=stations' $admin
$stationId = [regex]::Match($stationsPage.Content, "#(\d+) · $stationCode").Groups[1].Value
if (!$stationId) { throw 'The station create did not appear in the management page.' }
$null = Write-Form '/admin/manage' $admin $stationsPage @{entity='stations';id=$stationId;station_code=$stationCode;station_name='Smoke Station Edited';city='Smoke City'} 303
Assert-Text (Read-Page '/admin/manage?entity=stations' $admin) 'Smoke Station Edited'
$null = Write-Form '/logout' $admin (Read-Page '/admin' $admin) @{} 303
Write-Output 'PASS: OTP registration, roles, search, seat selection data, fares, duplicate rejection, cancellation, assistance, restoration conflict, restoration, reports and management views.'

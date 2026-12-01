# Test helper (CI only): copies a jr exe and swaps text inside its baked config for text of the SAME LENGTH (the config is plain UTF-8
# JSON inside an RCDATA resource; nothing else checks it). Used to point a release exe at a test web server in CI
# for the update-path tests. Never used on anything that is published.
param([Parameter(Mandatory)][string]$In, [Parameter(Mandatory)][string]$Out, [Parameter(Mandatory)][string]$ReleasePrefix,
      [string]$UpdateUrl = '', [string]$Local = 'http://127.0.0.1/')
$enc = [Text.Encoding]::GetEncoding(28591)   # latin1: bytes in, bytes out
$s = $enc.GetString([IO.File]::ReadAllBytes($In))
# 1. the release folder url (jar, library): http://127.0.0.1/<filler>/ with the same length
$local = $Local
$fill = $ReleasePrefix.Length - $local.Length - 1
if ($fill -lt 1) { throw 'prefix too short' }
$dir = 'd' * $fill
if ($s.Contains($ReleasePrefix)) { $s = $s.Replace($ReleasePrefix, "$local$dir/"); "release prefix replaced, local folder: $dir" } else { "release prefix not in this exe (fine for an exe without jar/library urls)" }
# 2. the update file url (only when asked) and the channel
if ($UpdateUrl) {
$m = [regex]::Match($s, '"url" : "(https://littlejlib\.github\.io/proj/update/proj\.json)"')
if (-not $m.Success) { throw 'update url not found' }
$new = ('"url" : "' + $UpdateUrl + '"').PadRight($m.Length)
if ($new.Length -ne $m.Length) { throw 'update url too long' }
$s = $s.Replace($m.Value, $new)
}
$c = '"channel" : "stable"'
if ($s.Contains($c)) { $s = $s.Replace($c, '"channel" : "beta"'.PadRight($c.Length)) }
[IO.File]::WriteAllBytes($Out, $enc.GetBytes($s))
"wrote $Out ($((Get-Item $Out).Length) bytes)"

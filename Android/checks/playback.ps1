function Read-HippoState($label){
$proc=adb shell pidof in.hippo.player
$recent=[bool](adb shell dumpsys activity recents | Select-String 'Recent #\d+:.*in.hippo.player')
$session=(adb shell dumpsys media_session) -join "`n"
$state=[regex]::Match($session,'(?s)package=in\.hippo\.player\s.*?PlaybackState \{state=(\w+).*?position=(\d+),.*?active item id=([-0-9]+)')
$stream=(adb shell dumpsys media.audio_flinger | Select-String '/\s*10616\s+' | Select-Object -First 1)
$frame=($stream -split '\s+' | Where-Object {$_ -match '^[A-F0-9]{8}$'} | Select-Object -Last 1)
"$label pid=$proc task=$recent state=$($state.Groups[1].Value) ms=$($state.Groups[2].Value) track=$($state.Groups[3].Value) frames=$frame"
}
function Test-HippoPair($label){Read-HippoState $label;Start-Sleep -Milliseconds 1500;Read-HippoState $label}
function Remove-HippoCard{
$xml=adb exec-out uiautomator dump /dev/tty
if(($xml -match 'task_view_single.*?bounds="\[173,208\]\[907,2015\]"') -and (adb shell dumpsys activity recents | Select-String 'Recent #1:.*in.hippo.player')){adb shell input swipe 528 1432 528 180 230;Start-Sleep -Milliseconds 900}else{throw "Hippo card not confirmed"}
}

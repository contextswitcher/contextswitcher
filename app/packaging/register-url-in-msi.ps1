# Adds the contextswitcher:// registration to a jpackage-built MSI, so that installing registers the
# links and uninstalling removes them - the same keys as scripts/register-url-handler.cmd (MADR 0042).
# jpackage has no option for it short of replacing its whole WiX source.
# Usage: register-url-in-msi.ps1 path\to\ContextSwitcher.msi
param([Parameter(Mandatory)][string] $Msi)
$ErrorActionPreference = 'Stop'

# The Windows Installer COM objects carry no type information, hence the late binding.
function Call($object, [string] $name, [object[]] $arguments, [string] $kind = 'InvokeMethod') {
    $object.GetType().InvokeMember($name, $kind, $null, $object, $arguments)
}

$installer = New-Object -ComObject WindowsInstaller.Installer
$database = Call $installer 'OpenDatabase' @((Resolve-Path $Msi).Path, 1) # 1: transacted

$view = Call $database 'OpenView' @('SELECT `File`, `Component_`, `FileName` FROM `File`')
Call $view 'Execute' $null | Out-Null
$file = $component = $null
while ($record = Call $view 'Fetch' $null) {
    # FileName is "short|long", or the long name alone.
    if ((Call $record 'StringData' @(3) 'GetProperty').Split('|')[-1] -eq 'ContextSwitcher.exe') {
        $file = Call $record 'StringData' @(1) 'GetProperty'
        $component = Call $record 'StringData' @(2) 'GetProperty'
    }
}
Call $view 'Close' $null | Out-Null
if (-not $file) { throw "No ContextSwitcher.exe in $Msi" }

function AddValue([string] $id, [string] $key, [string] $name, [string] $value) {
    $record = Call $installer 'CreateRecord' @(6)
    Call $record 'StringData' @(1, $id) 'SetProperty' | Out-Null
    Call $record 'IntegerData' @(2, 1) 'SetProperty' | Out-Null # 1: HKEY_CURRENT_USER
    Call $record 'StringData' @(3, $key) 'SetProperty' | Out-Null
    Call $record 'StringData' @(4, $name) 'SetProperty' | Out-Null # empty: the key's default value
    Call $record 'StringData' @(5, $value) 'SetProperty' | Out-Null
    Call $record 'StringData' @(6, $component) 'SetProperty' | Out-Null
    $insert = Call $database 'OpenView' @('INSERT INTO `Registry` (`Registry`, `Root`, `Key`, `Name`, `Value`, `Component_`) VALUES (?, ?, ?, ?, ?, ?)')
    Call $insert 'Execute' @($record) | Out-Null
    Call $insert 'Close' $null | Out-Null
}
$classes = 'Software\Classes\contextswitcher'
AddValue 'csUrl' $classes '' 'URL:ContextSwitcher deep link'
AddValue 'csUrlProtocol' $classes 'URL Protocol' ''
AddValue 'csUrlCommand' "$classes\shell\open\command" '' "`"[#$file]`" `"%1`""
Call $database 'Commit' $null | Out-Null
Write-Host "contextswitcher:// added to $Msi"

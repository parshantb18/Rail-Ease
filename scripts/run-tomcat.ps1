param(
    [string]$Tomcat = (Join-Path (Split-Path $PSScriptRoot -Parent) '.local/apache-tomcat-10.1.62'),
    [int]$Port = 18081
)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
$env:CATALINA_HOME = (Resolve-Path $Tomcat).Path
$env:CATALINA_BASE = Join-Path $project ('.local/tomcat-' + $Port)
if (!$env:JAVA_HOME) { $env:JAVA_HOME = Split-Path (Split-Path (Get-Command javac.exe).Source) }
foreach ($folder in 'conf','webapps','logs','work','temp') {
    New-Item -ItemType Directory -Force (Join-Path $env:CATALINA_BASE $folder) | Out-Null
}
Copy-Item (Join-Path $env:CATALINA_HOME 'conf/*') (Join-Path $env:CATALINA_BASE 'conf') -Recurse -Force
$configuration = Join-Path $env:CATALINA_BASE 'conf/server.xml'
$serverXml = Get-Content $configuration -Raw
$serverXml = $serverXml.Replace('port="8005"','port="-1"').Replace('<Connector port="8080"',('<Connector address="127.0.0.1" port="{0}"' -f $Port))
$serverXml = $serverXml.Replace('unpackWARs="true" autoDeploy="true"','unpackWARs="false" autoDeploy="false"')
Set-Content -Path $configuration -Value $serverXml -Encoding utf8
Copy-Item (Join-Path $project 'target/railease.war') (Join-Path $env:CATALINA_BASE 'webapps/railease.war') -Force
& (Join-Path $env:CATALINA_HOME 'bin/catalina.bat') run

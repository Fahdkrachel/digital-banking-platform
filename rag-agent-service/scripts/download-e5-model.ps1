$ErrorActionPreference = 'Stop'
$directory = Join-Path $PSScriptRoot '..\models\multilingual-e5-small'
[System.IO.Directory]::CreateDirectory($directory) | Out-Null
$base = 'https://huggingface.co/Xenova/multilingual-e5-small/resolve/main'
Invoke-WebRequest -Uri "$base/tokenizer.json" -OutFile (Join-Path $directory 'tokenizer.json')
Invoke-WebRequest -Uri "$base/onnx/model.onnx" -OutFile (Join-Path $directory 'model.onnx')
Write-Output "Modèle téléchargé dans $directory"

using namespace System.Management.Automation.Language

$ErrorActionPreference = 'Stop'
$utf8 = [Text.UTF8Encoding]::new($false, $true)
[Console]::OutputEncoding = $utf8

<#
@sps ps-inventory.returns-value
@what Detect declared outputs and explicit return expressions in a single callable.
@params Declaration - Parsed function, filter or class method.
@sideEffects none
@returns True for a non-void class method, a non-void output attribute or a return expression outside nested scopes.
#>
function Test-CallableReturnsValue([Ast]$Declaration) {
    if ($Declaration -is [FunctionMemberAst]) {
        return $null -ne $Declaration.ReturnType -and $Declaration.ReturnType.TypeName.FullName -notin 'void', 'System.Void'
    }

    foreach ($attribute in $Declaration.Body.ParamBlock.Attributes) {
        if ($attribute.TypeName.FullName -match '(^|\.)OutputType(Attribute)?$') {
            foreach ($argument in $attribute.PositionalArguments) {
                if ($argument.Extent.Text -notmatch '^\[?(System\.)?void\]?$') { return $true }
            }
        }
    }
    return $null -ne $Declaration.Body.Find({
        param($node)
        $node -is [ReturnStatementAst] -and $null -ne $node.Pipeline
    }, $false)
}

while ($null -ne ($record = [Console]::In.ReadLine())) {
    $index, $encoded = $record -split "`t", 2
    if ($index -notmatch '^[0-9]+$' -or $null -eq $encoded) { throw 'Expected index, tab and base64 source.' }
    $source = $utf8.GetString([Convert]::FromBase64String($encoded))
    $errors = $null
    $tree = [Parser]::ParseInput($source, [ref]$null, [ref]$errors)
    if ($errors.Count) {
        foreach ($problem in $errors) {
            [Console]::Error.WriteLine("${index}:$($problem.Extent.StartLineNumber): $($problem.Message)")
        }
        exit 1
    }

    # Class members contain a second FunctionDefinitionAst for the same method.
    $declarations = $tree.FindAll({
        param($node)
        $node -is [FunctionMemberAst] -or
            ($node -is [FunctionDefinitionAst] -and $node.Parent -isnot [FunctionMemberAst])
    }, $true)
    foreach ($declaration in $declarations) {
        $name = $declaration.Name
        if ($declaration -is [FunctionMemberAst]) { $name = "$($declaration.Parent.Name).$name" }
        $parameters = $declaration.Parameters
        if (!$parameters) { $parameters = $declaration.Body.ParamBlock.Parameters }
        $entry = [ordered]@{
            index = [int]$index
            name = $name
            start = $declaration.Extent.StartOffset
            end = $declaration.Extent.EndOffset
            params = @(foreach ($parameter in $parameters) { $parameter.Name.VariablePath.UserPath })
            returns = Test-CallableReturnsValue $declaration
            throws = @()
        }
        [Console]::WriteLine((ConvertTo-Json -InputObject $entry -Compress))
    }
}

# Runs ENSGA-AOVNS on every instance of fDRCFAJSP.
# Assumes the Q-learning server is running and the project has been built
# with:  mvn -q -DskipTests compile dependency:copy-dependencies -DoutputDirectory=target/lib
param(
    [string]$Data = "fDRCFAJSP",
    [int]$Population = 200,
    [int]$Generations = 250,
    [string]$Output = "results"
)

$classpath = "target/classes;target/lib/*;lib/pack/fms2bspack-0.0.1-jar-with-dependencies.jar"

Get-ChildItem $Data -Filter "0DAFJS*.txt" |
    Where-Object { $_.Name -notlike "*TPF*" } |
    Sort-Object Name |
    ForEach-Object {
        Write-Host "=== $($_.Name) ==="
        java -cp $classpath cc.c3q.algo.evolve.fms.run.EnsgaAovnsRunner `
            -i $_.FullName -p $Population -g $Generations -o $Output
    }

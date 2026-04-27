/**
 * Reproducer driver.
 *
 * Runs {@link GenerateCommand} and asserts that the side-effect of
 * {@code render(template:..., destination:...)} actually produced the
 * destination file.
 *
 * Expected:
 *   Groovy 4.0.x  -> destination file is written, exit 0
 *   Groovy 5.0.x  -> destination file is NOT written, exit 1
 *
 * The failure mode is silent: no exception, no warning, just a no-op.
 */
class Main {
    static void main(String[] args) {
        File baseDir = new File('.').canonicalFile
        ['A', 'B', 'C', 'D'].each {
            def f = new File(baseDir, "build/generated/${it}.groovy")
            if (f.exists()) f.delete()
        }

        println "Groovy runtime: ${GroovySystem.version}"
        println "Java runtime:   ${System.getProperty('java.version')}"
        println ''

        new GenerateCommand().execute(baseDir)

        println ''
        println '==== summary ===='
        int failures = 0
        ['A', 'B', 'C', 'D'].each {
            def f = new File(baseDir, "build/generated/${it}.groovy")
            def ok = f.exists()
            if (!ok) failures++
            println "  [${it}] ${ok ? 'PASS' : 'FAIL'} ${f}"
        }
        System.exit(failures == 0 ? 0 : 1)
    }
}

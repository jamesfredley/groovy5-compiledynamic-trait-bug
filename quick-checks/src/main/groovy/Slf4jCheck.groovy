// Quick check for the claimed Groovy 5 @Slf4j + LogASTTransformation regression.
// Per LoggingTransformer.java comment: "Instead of adding @Slf4j annotation and running
// LogASTTransformation (which throws NPE in VariableScopeVisitor during canonicalization
// in Groovy 5), manually inject the log field."
//
// If true, applying @Slf4j to a class should fail to compile or fail at canonicalisation
// on Groovy 5, but work on Groovy 4.

import groovy.transform.CompileStatic
import groovy.util.logging.Slf4j

@Slf4j
@CompileStatic
class WithSlf4j {
    void doSomething() {
        log.info("hello from WithSlf4j on Groovy ${GroovySystem.version}")
    }
}

@Slf4j
class WithSlf4jDynamic {
    void doSomething() {
        log.info("hello from WithSlf4jDynamic on Groovy ${GroovySystem.version}")
    }
}

@Slf4j
@CompileStatic
class WithSlf4jClosure {
    List<Integer> nums = [1, 2, 3]

    void doSomething() {
        nums.each { Integer n ->
            log.info("processing ${n}")
        }
    }
}

println "Groovy ${GroovySystem.version} on Java ${System.getProperty('java.version')}"
println ''
println "Test 1: @Slf4j on @CompileStatic class compiled successfully"
new WithSlf4j().doSomething()
println "  PASS"
println ''
println "Test 2: @Slf4j on dynamic class compiled successfully"
new WithSlf4jDynamic().doSomething()
println "  PASS"
println ''
println "Test 3: @Slf4j with @CompileStatic + closure compiled successfully"
new WithSlf4jClosure().doSomething()
println "  PASS"
println ''
println "All @Slf4j cases compiled and ran without NPE."

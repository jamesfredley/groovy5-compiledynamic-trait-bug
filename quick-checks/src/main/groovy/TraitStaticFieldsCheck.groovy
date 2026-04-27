// Quick check for the claimed Groovy 5 @CompileStatic trait + static fields bug under indy=false.
// Per ContainerSupport.groovy comment: "GROOVY-11907 fix in 5.0.6 is incomplete for indy=false:
// @CompileStatic on a trait with static fields still produces invalid bytecode for the static
// setter helpers (Trait$Helper.setContainer @0: dload_3 with only 2 locals)".
// Symptom: VerifyError 'get long/double overflows locals' during class init.

import groovy.transform.CompileStatic

@CompileStatic
trait TraitWithStaticFields {
    static String someName
    static Object container
    static Integer counter = 0

    static String getDefaultName() {
        someName ?: 'default'
    }

    static void setName(String name) {
        someName = name
    }
}

@CompileStatic
class StaticFieldConsumer implements TraitWithStaticFields {
    void useTrait() {
        setName('configured')
        println "  defaultName: ${defaultName}"
    }
}

println "Groovy ${GroovySystem.version} on Java ${System.getProperty('java.version')}"
println ''

println 'Test 1: load class implementing trait with static fields'
try {
    Class<?> c = StaticFieldConsumer.class
    println "  loaded: ${c.name}"
    println '  PASS class loading'
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println 'Test 2: instantiate and call'
try {
    new StaticFieldConsumer().useTrait()
    println '  PASS'
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}

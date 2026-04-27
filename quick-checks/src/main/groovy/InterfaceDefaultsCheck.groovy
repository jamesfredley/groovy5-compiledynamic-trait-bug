// Quick check for the claimed Groovy 5 interface-with-default-methods bug.
// Per ContainerGebConfiguration.groovy commit message: "Interface compiled with
// $getCallSiteArray() method causes JVM IncompatibleClassChangeError at runtime,
// only triggers downstream when consumer is compiled with -PgrailsIndy=false".
//
// If true, an interface with default methods + a class implementing it should fail at
// runtime with IncompatibleClassChangeError, but only with -PgrailsIndy=false.

import groovy.transform.CompileStatic

interface IConfig {
    String getName()
    default String getDescription() {
        "config[name=${getName()}]"
    }
    default void greet() {
        println "  greeted as ${getDescription()}"
    }
}

@CompileStatic
class ConfigImpl implements IConfig {
    String getName() { 'impl' }
}

@CompileStatic
class StaticConsumer {
    static String describe(IConfig c) {
        c.description
    }

    static void doGreet(IConfig c) {
        c.greet()
    }
}

println "Groovy ${GroovySystem.version} on Java ${System.getProperty('java.version')}"
println ''
def c = new ConfigImpl()

println 'Test 1: call default method directly on impl'
try {
    println "  description: ${c.description}"
    c.greet()
    println '  PASS'
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println 'Test 2: call default method via @CompileStatic consumer'
try {
    println "  description: ${StaticConsumer.describe(c)}"
    StaticConsumer.doGreet(c)
    println '  PASS'
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}

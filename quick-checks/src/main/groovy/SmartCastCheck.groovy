// Reproducer for the actual Groovy 5 @CompileStatic bug behind the original
// 'instanceof -> checkcast' claim in apache/grails-core PR #15557 (a6e9881ad5).
//
// The original commit message claimed Groovy 5 compiles `x instanceof Y` to `checkcast Y`
// directly. That is FALSE - bytecode shows `x instanceof Y` correctly emits the JVM
// `instanceof` instruction. The real bug is more subtle: Groovy 5 @CompileStatic
// incorrectly applies smart-cast (flow typing) to the variable in the **else** branch
// of an `if (cond && !(x instanceof Y))` construct, and then emits `checkcast Y` for
// any subsequent property access on x.
//
// In the else branch, x is genuinely NOT necessarily Y (the else fires whenever
// `cond` is false, regardless of `instanceof`). So when the smart-cast'd code path
// touches a property like `x.name`, the inserted `checkcast Y` throws ClassCastException.
//
// Expected:
//   Groovy 4.0.31 -> all four cases produce the right access on the right type, no exception
//   Groovy 5.0.6-SNAPSHOT -> case A throws ClassCastException

import groovy.transform.CompileStatic

abstract class Animal {
    String name
    boolean tame
}
class Cat extends Animal {
    int whiskerCount
}
class Dog extends Animal {
    int boneCount
}

// Anonymous-subclass hierarchy that mirrors MappingFactory$9 in Grails:
class AnimalFactory {
    static Animal createAnimal(String name) {
        // Anonymous inner class that extends Animal but is NOT a Cat or Dog.
        new Animal() {
            { this.name = name; this.tame = false }
        }
    }
}

@CompileStatic
class Tester {
    // Case A: the failing pattern from grails-core PR #15557 a6e9881ad5
    static String describeA(Animal animal) {
        if (animal.tame && !(animal instanceof Cat)) {
            return "tame non-cat ${animal.name}"
        } else {
            // BUG on Groovy 5: animal is smart-cast to Cat here, and `animal.name`
            // is compiled as `((Cat) animal).getName()` even though animal may not
            // be a Cat (when animal.tame is false, we land in else regardless of
            // instanceof). For an Animal-but-not-Cat with tame=false, the inserted
            // checkcast Cat throws ClassCastException.
            return "non-tame or cat ${animal.name}"
        }
    }

    // Case B: same logical condition but with isAssignableFrom (the workaround applied in PR)
    static String describeB(Animal animal) {
        if (animal.tame && !Cat.isAssignableFrom(animal.getClass())) {
            return "tame non-cat ${animal.name}"
        } else {
            return "non-tame or cat ${animal.name}"
        }
    }

    // Case C: simpler if/else without the AND - does smart-cast still misfire?
    static String describeC(Animal animal) {
        if (!(animal instanceof Cat)) {
            return "non-cat ${animal.name}"
        } else {
            return "cat ${animal.name}"
        }
    }

    // Case D: split the condition - does breaking it up avoid the bug?
    static String describeD(Animal animal) {
        if (animal.tame) {
            if (!(animal instanceof Cat)) {
                return "tame non-cat ${animal.name}"
            }
        }
        return "fallback ${animal.name}"
    }
}

println "Groovy ${GroovySystem.version} on Java ${System.getProperty('java.version')}"
println ''

Animal mystery = AnimalFactory.createAnimal('Whiskers')
println "mystery.class = ${mystery.class.name}"
println "mystery.tame = ${mystery.tame}"
println "mystery instanceof Cat = ${mystery instanceof Cat}"
println ''

println 'Case A: if (a.tame && !(a instanceof Cat)) { ... } else { use a.name }'
try {
    println "  result: ${Tester.describeA(mystery)}"
    println '  PASS'
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println 'Case B: replace instanceof with isAssignableFrom (the PR workaround)'
try {
    println "  result: ${Tester.describeB(mystery)}"
    println '  PASS'
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println 'Case C: simple if (!(a instanceof Cat)) { ... } else { ... }'
try {
    println "  result: ${Tester.describeC(mystery)}"
    println '  PASS'
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println 'Case D: split conditional, no AND with instanceof'
try {
    println "  result: ${Tester.describeD(mystery)}"
    println '  PASS'
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}

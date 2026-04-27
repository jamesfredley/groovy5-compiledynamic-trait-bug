// Compiled-only class so we can javap its bytecode for instanceof.
import groovy.transform.CompileStatic

interface IFoo {}
class CBar {}
class CSubBar extends CBar {}
abstract class AbstractAssoc {}
class OneToMany extends AbstractAssoc {}
class ManyToMany extends OneToMany {}

@CompileStatic
class BytecodeCheckClass {
    // simple instanceof
    static boolean simpleInstanceOf(Object x) {
        return x instanceof IFoo
    }

    // instanceof against class subtype
    static boolean classInstanceOf(AbstractAssoc x) {
        return x instanceof ManyToMany
    }

    // negated against subtype
    static boolean negatedSubtype(AbstractAssoc x) {
        return !(x instanceof ManyToMany)
    }

    // with property-like access
    static boolean propertyAccess(Object x) {
        return x.getClass() instanceof Class
    }

    // result captured in if
    static String ifBranchSubtype(AbstractAssoc x) {
        if (x instanceof ManyToMany) {
            return 'is M2M'
        }
        return 'not M2M'
    }
}

// Driver
println "Groovy ${GroovySystem.version} on Java ${System.getProperty('java.version')}"
println ''
def x = new OneToMany()
def y = new ManyToMany()
def z = new CBar()

println 'simpleInstanceOf(CBar) (expect false):'
try { println "  result: ${BytecodeCheckClass.simpleInstanceOf(z)}" } catch (Throwable t) { println "  THREW: ${t.class.simpleName}: ${t.message}" }

println 'classInstanceOf(OneToMany) (expect false, x is OneToMany not ManyToMany):'
try { println "  result: ${BytecodeCheckClass.classInstanceOf(x)}" } catch (Throwable t) { println "  THREW: ${t.class.simpleName}: ${t.message}" }

println 'classInstanceOf(ManyToMany) (expect true):'
try { println "  result: ${BytecodeCheckClass.classInstanceOf(y)}" } catch (Throwable t) { println "  THREW: ${t.class.simpleName}: ${t.message}" }

println 'negatedSubtype(OneToMany) (expect true):'
try { println "  result: ${BytecodeCheckClass.negatedSubtype(x)}" } catch (Throwable t) { println "  THREW: ${t.class.simpleName}: ${t.message}" }

println 'ifBranchSubtype(OneToMany) (expect "not M2M"):'
try { println "  result: ${BytecodeCheckClass.ifBranchSubtype(x)}" } catch (Throwable t) { println "  THREW: ${t.class.simpleName}: ${t.message}" }

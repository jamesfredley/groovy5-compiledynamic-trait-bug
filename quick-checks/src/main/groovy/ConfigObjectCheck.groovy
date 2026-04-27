// Quick check for the claimed Groovy 5 ConfigObject regression.
// Per apache/grails-core PR #15557 (NavigableMap.groovy comment): "ConfigObject from
// ConfigSlurper no longer behaves like a regular Map everywhere it was in Groovy 4;
// iteration triggers dynamic property creation that recurses infinitely".
//
// If true, iterating a nested ConfigObject and storing it into a regular Map should
// trigger a StackOverflowError on Groovy 5 but not on Groovy 4.

println "Groovy ${GroovySystem.version} on Java ${System.getProperty('java.version')}"
println ''

def configScript = '''
grails {
    application {
        name = 'demo'
    }
    datasource {
        url = 'jdbc:h2:mem:demo'
        username = 'sa'
        nested {
            deeper {
                value = 42
            }
        }
    }
}
spring {
    profiles = 'dev'
}
'''

def slurper = new ConfigSlurper()
ConfigObject parsed = slurper.parse(configScript)

println "Test 1: Iterate top-level ConfigObject keys"
try {
    parsed.keySet().each { key ->
        println "  key: ${key} -> ${parsed.get(key)?.class?.simpleName}"
    }
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println "Test 2: Deep recursive iteration via .each (the alleged trigger)"
def recurseCount = 0
def deepIter = null
deepIter = { ConfigObject co, int depth ->
    if (depth > 100) {
        println "  HALTED at depth 100 (would have been infinite)"
        return
    }
    recurseCount++
    co.each { k, v ->
        if (v instanceof ConfigObject) {
            deepIter(v, depth + 1)
        }
    }
}
try {
    deepIter(parsed, 0)
    println "  completed ${recurseCount} iterations, no stack overflow"
} catch (StackOverflowError e) {
    println "  THREW: StackOverflowError at recurseCount=${recurseCount}"
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println "Test 3: Putting ConfigObject into a LinkedHashMap (deep convert)"
def deepConvert = null
deepConvert = { Object src ->
    if (src instanceof Map) {
        def out = new LinkedHashMap()
        src.each { k, v -> out.put(k, deepConvert(v)) }
        return out
    }
    return src
}
try {
    def converted = deepConvert(parsed)
    println "  converted to ${converted.class.simpleName} with ${converted.size()} keys"
    println "  nested: ${converted['grails']['datasource']['nested']['deeper']['value']}"
} catch (StackOverflowError e) {
    println "  THREW: StackOverflowError"
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println "Test 4: Property access on a non-existent key (the 'dynamic property creation' claim)"
try {
    def beforeKeys = parsed.keySet().size()
    def x = parsed.nonexistent
    def afterKeys = parsed.keySet().size()
    println "  parsed.nonexistent returned: ${x?.class?.simpleName ?: 'null'}"
    println "  before keys: ${beforeKeys}, after keys: ${afterKeys}"
    if (afterKeys > beforeKeys) {
        println "  CONFIRMED: dynamic property creation happened on read"
    } else {
        println "  no dynamic property creation observed"
    }
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

println "Test 5: Merging two ConfigObjects (the failing pattern in NavigableMap)"
def configB = slurper.parse('''
grails {
    application {
        version = '1.0'
    }
    datasource {
        url = 'jdbc:h2:mem:other'
    }
}
''')
try {
    parsed.merge(configB)
    println "  merge ok: parsed.grails.application.version = ${parsed.grails.application.version}"
    println "  merge ok: parsed.grails.datasource.url = ${parsed.grails.datasource.url}"
} catch (StackOverflowError e) {
    println "  THREW: StackOverflowError during merge()"
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}
println ''

// Test 6: faithful reproducer of the ConfigMapSpec 'should support merging ConfigObject maps' test
// in grails-bootstrap. Dot-key syntax in ConfigSlurper produces a ConfigObject where the same
// data exists under both nested and flat keys: `test.another = true` becomes BOTH config['test'].another=true
// AND config['test.another']=true. Iterating that map and recursively merging the nested
// ConfigObject re-encounters the flat key, which (in the SOF case) re-triggers dynamic property
// creation that re-references the same nested ConfigObject -> infinite recursion in
// mergeMaps -> mergeMapEntry -> mergeMaps.
println "Test 6: Faithful ConfigMapSpec reproducer - dot key + nested ConfigObject"
def dotKeyConfig = slurper.parse('''
foo {
    bar = "good"
}
test.another = true
''')

// Mimic the merge logic from grails-bootstrap NavigableMap (post-revert: no ConfigObject conversion)
def merged = new LinkedHashMap()
def mergeMaps
def mergeEntry
mergeMaps = { Map source ->
    for (entry in source) {
        mergeEntry(entry.key.toString(), entry.value)
    }
}
mergeEntry = { String key, Object value ->
    if (value instanceof Map) {
        mergeMaps((Map) value)
    } else {
        merged.put(key, value)
    }
}

try {
    mergeMaps(dotKeyConfig)
    println "  merged ok: ${merged}"
} catch (StackOverflowError e) {
    println "  THREW: StackOverflowError during merge of dot-key ConfigObject"
} catch (Throwable t) {
    println "  THREW: ${t.class.simpleName}: ${t.message}"
}

import groovy.transform.CompileStatic

/**
 * Mirrors {@code GenerateControllerCommand} from grails-scaffolding.
 *
 * {@code @CompileStatic} class implementing the trait. The {@code render(...)}
 * call uses named-argument syntax, which Groovy compiles into a
 * {@code render(Map)} call that goes through the {@code @Delegate}-generated
 * forwarder on the implementing class.
 */
@CompileStatic
class GenerateCommand implements BaseCommand {

    @Override
    boolean handle() {
        println "[GenerateCommand.handle()] templateRenderer = ${templateRenderer}"
        println ''

        println "[A] named-arg via @Delegate forwarder: render(template:..., destination:...)"
        render(template: 'Controller.groovy',
               destination: file('build/generated/A.groovy'),
               model: [name: 'A'],
               overwrite: true)
        println "[A] file exists? ${new File('build/generated/A.groovy').exists()}"
        println ''

        println "[B] named-arg directly on field: templateRenderer.render(template:..., destination:...)"
        templateRenderer.render(template: 'Controller.groovy',
                                destination: file('build/generated/B.groovy'),
                                model: [name: 'B'],
                                overwrite: true)
        println "[B] file exists? ${new File('build/generated/B.groovy').exists()}"
        println ''

        println "[C] explicit Map literal via @Delegate forwarder: render([template:..., destination:...])"
        render([template: 'Controller.groovy',
                destination: file('build/generated/C.groovy'),
                model: [name: 'C'],
                overwrite: true] as Map<String, Object>)
        println "[C] file exists? ${new File('build/generated/C.groovy').exists()}"
        println ''

        println "[D] typed overload via @Delegate forwarder: render(File,File,Map,boolean)"
        render(new File('Controller.groovy'),
               new File('build/generated/D.groovy'),
               [name: 'D'] as Map,
               true)
        println "[D] file exists? ${new File('build/generated/D.groovy').exists()}"

        return true
    }
}

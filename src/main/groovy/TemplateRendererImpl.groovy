import groovy.transform.CompileStatic

/**
 * Mirrors {@code grails.dev.commands.template.TemplateRendererImpl} from grails-core,
 * with {@code render(Map)} body already statically-typed (matching the post-fix
 * shape from grails-core commit 0270152be9). The bug still reproduces here
 * because the failure happens at the call site, not inside this body.
 */
@CompileStatic
class TemplateRendererImpl implements TemplateRenderer {

    private final File baseDir

    TemplateRendererImpl(File baseDir) {
        this.baseDir = baseDir
    }

    /**
     * Re-dispatch a named-argument call to the typed overload.
     * Identical shape to the original Grails impl prior to commit 0270152be9.
     */
    @Override
    void render(Map<String, Object> namedArguments) {
        if (!namedArguments?.get('template') || !namedArguments?.get('destination')) {
            return
        }
        File template = file(namedArguments.get('template'))
        File destination = file(namedArguments.get('destination'))
        Object modelArg = namedArguments.get('model')
        Map model = modelArg instanceof Map ? (Map) modelArg : [:]
        boolean overwrite = namedArguments.get('overwrite') as Boolean ?: false
        render(template, destination, model, overwrite)
    }

    @Override
    void render(File template, File destination, Map model, boolean overwrite) {
        println "  [TemplateRendererImpl.render(File,File,Map,boolean)] ENTERED"
        println "    template    = ${template}"
        println "    destination = ${destination}"
        println "    model       = ${model}"
        println "    overwrite   = ${overwrite}"
        destination.parentFile?.mkdirs()
        destination.text = "rendered from ${template.name} with model=${model}"
        println "  [TemplateRendererImpl.render(File,File,Map,boolean)] WROTE ${destination}"
    }

    @Override
    File template(Object location) {
        new File(baseDir, "templates/${location}")
    }

    @Override
    File file(Object path) {
        path instanceof File ? (File) path : new File(baseDir, path.toString())
    }
}

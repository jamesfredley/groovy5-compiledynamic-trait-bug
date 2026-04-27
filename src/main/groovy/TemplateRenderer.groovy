/**
 * Mirrors {@code grails.dev.commands.template.TemplateRenderer} from grails-core.
 *
 * Multi-overload interface where the named-argument entry point dispatches to
 * the statically-typed overloads.
 */
interface TemplateRenderer {

    /**
     * Render with the given named arguments.
     * Named keys are 'template', 'destination', 'model', 'overwrite'.
     */
    void render(Map<String, Object> namedArguments)

    void render(File template, File destination, Map model, boolean overwrite)

    /** Resolve a template location into a File. */
    File template(Object location)

    /** Resolve any path-ish argument into a File. */
    File file(Object path)
}

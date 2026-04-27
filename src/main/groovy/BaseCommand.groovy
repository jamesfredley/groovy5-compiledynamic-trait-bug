/**
 * Mirrors {@code grails.dev.commands.GrailsApplicationCommand} (the trait form).
 *
 * The trait holds a {@code @Delegate} field of type {@link TemplateRenderer}, so
 * any subtype gets {@code render(Map)} (and the typed overloads) as forwarders.
 */
trait BaseCommand {
    @Delegate
    TemplateRenderer templateRenderer

    /**
     * Set up state and run the abstract handler. Mirrors
     * {@code GrailsApplicationCommand.handle(ExecutionContext)}.
     */
    boolean execute(File baseDir) {
        this.templateRenderer = new TemplateRendererImpl(baseDir)
        handle()
    }

    abstract boolean handle()
}

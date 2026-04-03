package com.claudecode.cli.commands;

/**
 * /model - Shows or changes the current model.
 */
public class ModelCommand implements SlashCommand {

    private String currentModel;

    public ModelCommand() {
        this.currentModel = "claude-sonnet-4-20250514";
    }

    public ModelCommand(String initialModel) {
        this.currentModel = initialModel != null ? initialModel : "claude-sonnet-4-20250514";
    }

    @Override
    public String name() {
        return "model";
    }

    @Override
    public String description() {
        return "Show or change the current model";
    }

    @Override
    public String argumentHint() {
        return "<model-name>";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        if (args == null || args.isBlank()) {
            context.println("Current model: " + currentModel);
        } else {
            String newModel = args.trim();
            String oldModel = currentModel;
            currentModel = newModel;
            context.println("Model changed from " + oldModel + " to " + newModel);
        }
    }

    /**
     * Returns the current model name.
     */
    public String getCurrentModel() {
        return currentModel;
    }
}

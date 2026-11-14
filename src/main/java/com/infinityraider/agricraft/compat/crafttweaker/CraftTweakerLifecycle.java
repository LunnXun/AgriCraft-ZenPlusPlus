package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.CraftTweakerAPI;
import crafttweaker.CrafttweakerImplementationAPI;
import crafttweaker.api.player.IPlayer;
import crafttweaker.runtime.ILogger;
import crafttweaker.runtime.ScriptLoader;
import crafttweaker.runtime.events.CrTLoaderLoadingEvent;
import crafttweaker.util.IEventHandler;

public final class CraftTweakerLifecycle {
    private static boolean registered;

    private CraftTweakerLifecycle() {
    }

    public static void register() {
        if (registered) return;
        CraftTweakerAPI.tweaker.registerLoadStartedEvent(new IEventHandler<CrTLoaderLoadingEvent.Started>() {
            @Override
            public void handle(CrTLoaderLoadingEvent.Started event) {
                PlantScriptRegistry.INSTANCE.begin(event.getLoader(), event.isSyntaxCommand());
            }
        });
        CraftTweakerAPI.tweaker.registerLoadFinishedEvent(new IEventHandler<CrTLoaderLoadingEvent.Finished>() {
            @Override
            public void handle(CrTLoaderLoadingEvent.Finished event) {
                PlantScriptRegistry.INSTANCE.finish(event.getLoader(),
                        event.getLoader().getLoaderStage() == ScriptLoader.LoaderStage.LOADED_SUCCESSFUL);
            }
        });
        CraftTweakerAPI.tweaker.registerLoadAbortedEvent(new IEventHandler<CrTLoaderLoadingEvent.Aborted>() {
            @Override
            public void handle(CrTLoaderLoadingEvent.Aborted event) {
                PlantScriptRegistry.INSTANCE.abort(event.getLoader());
            }
        });
        CrafttweakerImplementationAPI.logger.addLogger(new ErrorTracker());
        registered = true;
    }

    private static final class ErrorTracker implements ILogger {
        @Override public void logError(String message) { PlantScriptRegistry.INSTANCE.error(); }
        @Override public void logError(String message, Throwable error) { PlantScriptRegistry.INSTANCE.error(); }
        @Override public void logCommand(String message) { }
        @Override public void logInfo(String message) { }
        @Override public void logWarning(String message) { }
        @Override public void logPlayer(IPlayer player) { }
        @Override public void logDefault(String message) { }
        @Override public boolean isLogDisabled() { return false; }
        @Override public void setLogDisabled(boolean value) { }
    }
}

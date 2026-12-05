package org.dustyroom.notes.support.scenario;

@FunctionalInterface
public interface ScenarioFactory<C> {
    C create() throws Exception;
}

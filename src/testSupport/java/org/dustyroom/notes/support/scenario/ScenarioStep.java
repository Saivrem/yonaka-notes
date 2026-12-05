package org.dustyroom.notes.support.scenario;

@FunctionalInterface
public interface ScenarioStep<C> {
    void run(C context) throws Exception;
}

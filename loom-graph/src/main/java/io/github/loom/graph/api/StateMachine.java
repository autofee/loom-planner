package io.github.loom.graph.api;
import io.github.loom.graph.model.RunResult;
import io.github.loom.graph.model.StepRequest;
import io.github.loom.graph.model.StepResult;

public interface StateMachine<C, S> {

    RunResult<S> run(String startNodeId, S initialState, C context);

    StepResult<S> step(StepRequest<C, S> request);
}

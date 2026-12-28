package tech.kayys.aqli.runtime.tool;

import tech.kayys.aljabr.core.tool.ToolCallParseResult;
import tech.kayys.aljabr.core.tool.ToolCallParserRegistry;
import tech.kayys.aljabr.spi.inference.ToolCallProtocolDescriptor;
import tech.kayys.aqli.spi.inference.InferenceRequest;

import java.util.Objects;

/**
 * Runtime entry point for parsing model output that may contain tool calls.
 *
 * <p>The caller supplies the protocol descriptor resolved from the selected
 * model/response configuration. The service delegates parsing to Aljabr's
 * registered protocol adapter and preserves its recoverable diagnostics.</p>
 *
 * <p>This service does not validate tool arguments, authorize tool access,
 * resolve tool implementations, dispatch calls, or execute them. Those
 * operations belong to AQLI's tool execution boundary.</p>
 */
public final class ToolCallParsingService {

    private final ToolCallParserRegistry parsers;

    public ToolCallParsingService(ToolCallParserRegistry parsers) {
        this.parsers = Objects.requireNonNull(parsers, "parsers");
    }

    /**
     * Parses output using the protocol explicitly declared on {@code request}.
     *
     * @param request inference request declaring a tool call protocol
     * @param modelOutput untrusted model output
     * @return parsed calls and diagnostics
     * @throws IllegalStateException if the request does not declare a tool call protocol
     */
    public ToolCallParseResult parse(
            InferenceRequest request,
            String modelOutput) {
        Objects.requireNonNull(request, "request");
        ToolCallProtocolDescriptor protocol = request.getToolCallProtocol();
        if (protocol == null) {
            throw new IllegalStateException("InferenceRequest does not declare a toolCallProtocol");
        }
        return parse(protocol, modelOutput);
    }

    /**
     * Parses output using the parser registered for the selected protocol.
     *
     * @param protocol protocol declared by the model/response configuration
     * @param modelOutput untrusted model output
     * @return parsed calls and diagnostics
     * @throws IllegalArgumentException if no parser is registered for the protocol
     */
    public ToolCallParseResult parse(
            ToolCallProtocolDescriptor protocol,
            String modelOutput) {
        Objects.requireNonNull(protocol, "protocol");
        Objects.requireNonNull(modelOutput, "modelOutput");
        return parsers.require(protocol).parseResult(modelOutput);
    }
}

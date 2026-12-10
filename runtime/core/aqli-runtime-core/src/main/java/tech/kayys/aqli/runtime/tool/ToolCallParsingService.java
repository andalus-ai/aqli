package tech.kayys.aqli.runtime.tool;

import tech.kayys.aljabr.core.tool.ToolCallParseResult;
import tech.kayys.aljabr.core.tool.ToolCallParserRegistry;
<<<<<<< HEAD
import tech.kayys.aljabr.core.tool.ToolCallProtocolDescriptor;
=======
import tech.kayys.aljabr.spi.inference.ToolCallProtocolDescriptor;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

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
<<<<<<< HEAD
=======
     * Parses output using the protocol explicitly carried by an inference request.
     *
     * @throws IllegalStateException if the request has no configured tool-call protocol
     */
    public ToolCallParseResult parse(
            tech.kayys.aqli.spi.inference.InferenceRequest request,
            String modelOutput) {
        Objects.requireNonNull(request, "request");
        ToolCallProtocolDescriptor protocol = request.getToolCallProtocol();
        if (protocol == null) {
            throw new IllegalStateException("Inference request does not declare a tool-call protocol");
        }
        return parse(protocol, modelOutput);
    }

    /**
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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

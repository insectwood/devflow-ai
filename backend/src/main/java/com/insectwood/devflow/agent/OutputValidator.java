package com.insectwood.devflow.agent;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Format validation of an answer: one JSON value that conforms to the agent's schema. */
@Component
class OutputValidator {

    /** One code fence around the whole answer. */
    private static final Pattern FENCE =
            Pattern.compile("\\A\\s*```(?:json)?[ \\t]*\\R(.*?)\\R?\\s*```\\s*\\z", Pattern.DOTALL);

    private final ObjectMapper objectMapper;
    private final SchemaRegistry schemas = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

    OutputValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Either the value or the errors, which name locations and rules and never quote the answer. */
    record Result<O>(O value, String json, List<String> errors) {

        static <O> Result<O> invalid(List<String> errors) {
            return new Result<>(null, null, errors);
        }
    }

    <O> Result<O> validate(String answer, String schema, Class<O> type) {
        Matcher fence = FENCE.matcher(answer);
        JsonNode node;
        try {
            node = objectMapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(fence.matches() ? fence.group(1) : answer);
        } catch (JacksonException e) {
            return Result.invalid(List.of("$: not a JSON value"));
        }
        if (node.isMissingNode()) {
            return Result.invalid(List.of("$: not a JSON value"));
        }
        if (!isStorable(node)) {
            return Result.invalid(List.of("$: contains a NUL or an unpaired surrogate character"));
        }
        List<Error> errors = schemas.getSchema(schema, InputFormat.JSON).validate(node);
        if (!errors.isEmpty()) {
            return Result.invalid(errors.stream().map(OutputValidator::describe).toList());
        }
        try {
            return new Result<>(objectMapper.treeToValue(node, type), node.toString(), List.of());
        } catch (JacksonException e) {
            return Result.invalid(List.of("$: does not fit the expected types"));
        }
    }

    /** The database cannot store U+0000 or half of a surrogate pair. */
    private static boolean isStorable(JsonNode node) {
        if (node.isString()) {
            return isStorable(node.asString());
        }
        if (node.isObject() && !node.propertyNames().stream().allMatch(OutputValidator::isStorable)) {
            return false;
        }
        return node.valueStream().allMatch(OutputValidator::isStorable);
    }

    private static boolean isStorable(String text) {
        // A paired surrogate is one code point outside the surrogate range
        return text.codePoints()
                .noneMatch(c -> c == 0 || (c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE));
    }

    private static String describe(Error error) {
        String location = error.getInstanceLocation().toString();
        String text = (location.isEmpty() ? "$" : location) + ": " + error.getKeyword();
        // A missing property is named by the schema; an unexpected one would be named by the answer
        return "required".equals(error.getKeyword()) ? text + " " + error.getProperty() : text;
    }
}

package ma.emsi.olv2.diagnosis.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public record InferenceResponseDto(
        @JsonProperty("predicted_class") String predictedClass,
        @JsonProperty("confidence") double confidence,
        @JsonProperty("probabilities") Map<String, Double> probabilities,
        @JsonProperty("status") String status,
        @JsonProperty("temperature") double temperature,
        @JsonProperty("abstention_threshold") double abstentionThreshold,
        @JsonProperty("model_version") String modelVersion,
        @JsonProperty("weights_status") String weightsStatus,
        @JsonProperty("inference_time_ms") long inferenceTimeMs
) {}

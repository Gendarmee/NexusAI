package by.gendarme.chatservice.dto;

import java.util.List;

public record OpenAiModelList(String object, List<OpenAiModel> data) {
    public static OpenAiModelList of(List<OpenAiModel> models) {
        return new OpenAiModelList("list", models);
    }
}

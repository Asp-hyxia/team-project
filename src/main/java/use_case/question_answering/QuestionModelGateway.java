package use_case.question_answering;

import java.util.function.Consumer;

/** Answers from supplied references using a replaceable model adapter. */
public interface QuestionModelGateway {
    /**
     * Requests a complete answer from the model.
     *
     * @param prompt the question, references, and conversation context
     * @return the completed answer or a request for another source
     * @throws CourseQuestionException if the model request fails
     */
    String answer(AnswerPrompt prompt) throws CourseQuestionException;

    /**
     * Emits text in order on the calling thread when the model supports streaming.
     *
     * @param prompt the question, references, and conversation context
     * @param onAnswerDelta receives each fragment in order
     * @return the complete model response
     * @throws CourseQuestionException if the model request fails
     */
    default String answer(AnswerPrompt prompt, Consumer<String> onAnswerDelta) throws CourseQuestionException {
        return answer(prompt);
    }
}

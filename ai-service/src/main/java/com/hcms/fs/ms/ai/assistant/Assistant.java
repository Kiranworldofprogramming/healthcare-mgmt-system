package com.hcms.fs.ms.ai.assistant;

import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.service.UserMessage;

/** LangChain4j writes the code behind this: it talks to the AI and runs the tools that it asks for. */
interface Assistant {

    // Passed as content rather than as text, so that {{...}} in a message is not treated as a template.
    String chat(@UserMessage TextContent message);
}

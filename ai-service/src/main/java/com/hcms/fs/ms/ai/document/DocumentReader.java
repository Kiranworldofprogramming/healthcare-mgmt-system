package com.hcms.fs.ms.ai.document;

import dev.langchain4j.data.message.Content;
import dev.langchain4j.service.UserMessage;
import java.util.List;

/** LangChain4j writes the code behind this: it asks the AI for JSON and turns it into the record. */
interface DocumentReader {

    DocumentAnalysis read(@UserMessage List<Content> document);
}

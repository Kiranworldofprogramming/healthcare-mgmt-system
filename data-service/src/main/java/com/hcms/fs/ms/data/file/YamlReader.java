package com.hcms.fs.ms.data.file;

import java.time.Clock;
import java.util.List;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.nodes.Tag;
import org.yaml.snakeyaml.representer.Representer;
import org.yaml.snakeyaml.resolver.Resolver;

final class YamlReader {

    /** Keeps values as they are written. YAML would read a phone number such as 0123 as 83. */
    private static class TextOnly extends Resolver {
        @Override
        protected void addImplicitResolvers() {
            addImplicitResolver(Tag.NULL, NULL, "~nN\0");
            addImplicitResolver(Tag.NULL, EMPTY, null);
        }
    }

    private YamlReader() {
    }

    static List<DataFile> read(byte[] content, Clock clock) {
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        var dumper = new DumperOptions();
        // The safe constructor makes only maps, lists and simple values, whatever the file asks for.
        var yaml = new Yaml(
                new SafeConstructor(options), new Representer(dumper), dumper, options, new TextOnly());
        Object root = yaml.load(Format.text(content));
        return RecordTree.read(root, clock);
    }
}

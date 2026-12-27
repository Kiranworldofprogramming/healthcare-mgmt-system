package com.hcms.fs.ms.data.load;

import com.hcms.fs.ms.data.file.DataFile;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Loads one kind of file. */
public interface Loader {

    /** @param help what to write in it, or "" if the name says enough */
    record Column(String name, boolean required, String help) {

        static Column required(String name, String help) {
            return new Column(name, true, help);
        }

        static Column optional(String name, String help) {
            return new Column(name, false, help);
        }
    }

    /** @param skipped records that were already there, which are never changed */
    record Loaded(int added, int skipped) {
    }

    /** Also the name of the sample file. */
    String name();

    String about();

    List<Column> columns();

    /** @param admin the username of who is loading it */
    Loaded load(DataFile file, String admin);

    /** Always the same id for the same ref, so other files can refer to it and nothing is loaded twice. */
    static String idFor(String kind, String ref) {
        return UUID.nameUUIDFromBytes((kind + ":" + ref.toLowerCase()).getBytes(StandardCharsets.UTF_8))
                .toString();
    }
}

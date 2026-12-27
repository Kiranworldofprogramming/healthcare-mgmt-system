package com.hcms.fs.ms.data.load;

import com.hcms.fs.ms.data.file.BadFileException;
import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Format;
import com.hcms.fs.ms.data.load.Loader.Column;
import com.hcms.fs.ms.data.load.Loader.Loaded;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Works out what each table is from its column names, and loads them in the order they need. Most files have
 * one table, but a workbook can have a sheet for each kind.
 */
@Service
public class ImportService {

    private static final Logger logger = LoggerFactory.getLogger(ImportService.class);
    private static final int MOST_PROBLEMS = 50;

    public record Upload(String fileName, byte[] content) {
    }

    public enum Outcome {
        LOADED,
        FAILED,
        /** Another file failed first. */
        NOT_TRIED
    }

    /**
     * @param fileName with the name of the table, if the file has several
     * @param kind which loader it is for, or null if that is not clear
     */
    public record Result(
            String fileName, String kind, Outcome outcome, int added, int skipped, List<String> problems) {
    }

    private record Prepared(String title, DataFile file, int position) {
    }

    private final List<Loader> loaders;
    private final Clock clock;

    /** @param loaders in the order of their @Order */
    public ImportService(List<Loader> loaders, Clock clock) {
        this.loaders = loaders;
        this.clock = clock;
    }

    public List<Loader> loaders() {
        return loaders;
    }

    /**
     * Stops at the first table that fails, because later ones usually refer to it. Runs one upload at a time,
     * so that two admins cannot add the same records.
     */
    public synchronized List<Result> load(List<Upload> uploads, String admin) {
        List<Result> results = new ArrayList<>();
        List<Prepared> prepared = new ArrayList<>();
        for (Upload upload : uploads) {
            try {
                List<DataFile> tables = Format.read(upload.fileName(), upload.content(), clock);
                for (DataFile table : tables) {
                    String title = tables.size() == 1
                            ? upload.fileName()
                            : upload.fileName() + " (" + table.name() + ")";
                    try {
                        prepared.add(new Prepared(title, table, identify(table.columns())));
                    } catch (BadFileException e) {
                        results.add(failed(title, null, e));
                    }
                }
            } catch (BadFileException e) {
                results.add(failed(upload.fileName(), null, e));
            }
        }
        prepared.sort(Comparator.comparingInt(Prepared::position));
        boolean stopped = !results.isEmpty();
        for (Prepared p : prepared) {
            Loader loader = loaders.get(p.position());
            String fileName = p.title();
            if (stopped) {
                results.add(new Result(fileName, loader.name(), Outcome.NOT_TRIED, 0, 0, List.of()));
                continue;
            }
            try {
                Loaded loaded = loader.load(p.file(), admin);
                logger.info("{} loaded {}: {} added, {} skipped", admin, loader.name(), loaded.added(),
                        loaded.skipped());
                results.add(new Result(fileName, loader.name(), Outcome.LOADED, loaded.added(), loaded.skipped(),
                        List.of()));
            } catch (BadFileException e) {
                stopped = true;
                results.add(failed(fileName, loader.name(), e));
            }
        }
        return results;
    }

    private int identify(List<String> columns) {
        Set<String> given = ignoringCase(columns);
        int closest = 0;
        int fewestWrong = Integer.MAX_VALUE;
        boolean anyShared = false;
        for (int i = 0; i < loaders.size(); i++) {
            Set<String> expected = names(loaders.get(i));
            // Optional columns may be left out, as people do in JSON.
            if (expected.containsAll(given) && given.containsAll(requiredNames(loaders.get(i)))) {
                return i;
            }
            int shared = (int) expected.stream().filter(given::contains).count();
            anyShared |= shared > 0;
            // Missing columns and unknown ones both count.
            int wrong = expected.size() + given.size() - 2 * shared;
            if (wrong < fewestWrong) {
                fewestWrong = wrong;
                closest = i;
            }
        }
        if (!anyShared) {
            throw new BadFileException("The column names do not match any of the files below");
        }
        Set<String> missing = requiredNames(loaders.get(closest));
        missing.removeAll(given);
        Set<String> unknown = ignoringCase(columns);
        unknown.removeAll(names(loaders.get(closest)));
        List<String> problems = new ArrayList<>();
        problems.add("The columns do not match any file. The closest is " + loaders.get(closest).name());
        if (!missing.isEmpty()) {
            problems.add("Missing: " + String.join(", ", missing));
        }
        if (!unknown.isEmpty()) {
            problems.add("Not expected: " + String.join(", ", unknown));
        }
        throw new BadFileException(problems);
    }

    private static Set<String> names(Loader loader) {
        return ignoringCase(loader.columns().stream().map(Column::name).toList());
    }

    private static Set<String> requiredNames(Loader loader) {
        return ignoringCase(loader.columns().stream().filter(Column::required).map(Column::name).toList());
    }

    private static Set<String> ignoringCase(List<String> names) {
        Set<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        set.addAll(names);
        return set;
    }

    private static Result failed(String title, String kind, BadFileException e) {
        List<String> problems = e.problems();
        if (problems.size() > MOST_PROBLEMS) {
            problems = new ArrayList<>(problems.subList(0, MOST_PROBLEMS));
            problems.add("And " + (e.problems().size() - MOST_PROBLEMS) + " more");
        }
        return new Result(title, kind, Outcome.FAILED, 0, 0, problems);
    }
}

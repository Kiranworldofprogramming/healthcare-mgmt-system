package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.required;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import com.hcms.fs.ms.data.file.BadFileException;
import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Doctor;
import com.hcms.fs.ms.data.model.Patient;
import com.mongodb.DBRef;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.bson.Document;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Adds logins for doctors and patients. It cannot add admins, because these passwords are in a file. */
@Component
@Order(3)
public class LoginLoader implements Loader {

    private enum Role {
        DOCTOR,
        PATIENT
    }

    private record NewLogin(String username, String email, Role role, String password) {
    }

    // The rule of auth-service.
    private static final Pattern PASSWORD =
            Pattern.compile("^(?=.*[A-Z])(?=.*[@$!%*?&#])(?=.*\\d)[A-Za-z\\d@$!%*?&#]{6,40}$");

    private final Records records;
    private final MongoTemplate mongo;
    private final PasswordEncoder encoder;

    public LoginLoader(Records records, MongoTemplate mongo, PasswordEncoder encoder) {
        this.records = records;
        this.mongo = mongo;
        this.encoder = encoder;
    }

    @Override
    public String name() {
        return "logins";
    }

    @Override
    public String about() {
        return "Usernames and passwords for doctors and patients who are already loaded. Admins cannot be added.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("username", "3 to 20 characters"),
                required("email", "The email of a doctor or patient"),
                required("role", "DOCTOR or PATIENT"),
                required("password", "6 to 40 characters, with an uppercase letter, a number and one of @ $ ! % * ? & #"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        Map<String, String> emailByUsername = new HashMap<>();
        Set<String> usedEmails = new HashSet<>();
        for (Document user : mongo.getCollection("users").find()) {
            emailByUsername.put(user.getString("username"), user.getString("email"));
            usedEmails.add(user.getString("email"));
        }
        var doctors = records.by(Doctor.class, Doctor::email);
        var patients = records.by(Patient.class, Patient::email);

        var usernames = new DataFile.Unique();
        var emails = new DataFile.Unique();
        List<NewLogin> added = new ArrayList<>();
        int skipped = 0;
        for (Row row : file.rows()) {
            var login = new NewLogin(row.text("username", 20), row.email("email"),
                    row.choice("role", Role.class), row.text("password", 40));
            usernames.check(row, "username", login.username());
            emails.check(row, "email", login.email());
            if (login.username() != null && login.username().length() < 3) {
                row.problem("username", "must be 3 characters or more");
            }
            if (login.password() != null && !PASSWORD.matcher(login.password()).matches()) {
                row.problem("password",
                        "needs 6 characters or more, an uppercase letter, a number and one of @ $ ! % * ? & #");
            }
            if (!row.ok()) {
                continue;
            }
            if (usedEmails.contains(login.email())) {
                skipped++;
            } else if (emailByUsername.containsKey(login.username())) {
                row.problem("username", "is taken by someone else");
            } else if (!(login.role() == Role.DOCTOR ? doctors : patients).containsKey(login.email())) {
                row.problem("email", "there is no " + login.role().name().toLowerCase()
                        + " with this email. Load doctors and patients first");
            } else {
                added.add(login);
            }
        }
        file.requireValid();

        List<Document> users = new ArrayList<>();
        for (NewLogin login : added) {
            users.add(new Document("username", login.username())
                    .append("password", encoder.encode(login.password()))
                    .append("email", login.email())
                    .append("roles", List.of(new DBRef("roles", roleId(login.role())))));
        }
        if (!users.isEmpty()) {
            mongo.getCollection("users").insertMany(users);
        }
        return new Loaded(users.size(), skipped);
    }

    private Object roleId(Role role) {
        Document found = mongo.findOne(query(where("name").is("ROLE_" + role)), Document.class, "roles");
        if (found == null) {
            throw new BadFileException("The roles are missing. Start auth-service once, which adds them.");
        }
        return found.get("_id");
    }
}

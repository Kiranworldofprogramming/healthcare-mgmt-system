// Creates .env from .env.example with fresh random secrets. Never overwrites an existing .env.
import { randomBytes } from "node:crypto";
import { existsSync, readFileSync, writeFileSync } from "node:fs";

if (existsSync(".env")) {
  console.log(".env already exists, leaving it as it is.");
} else {
  const mongoPassword = randomBytes(16).toString("hex");
  const values = {
    AUTH_SECRET: randomBytes(32).toString("hex"),
    MONGO_ROOT_PASSWORD: mongoPassword,
    MONGODB_URI: `mongodb://root:${mongoPassword}@localhost:27017/healthcare?authSource=admin`,
    SEED_PASSWORD: randomBytes(9).toString("base64url"),
  };
  let env = readFileSync(".env.example", "utf8");
  for (const [key, value] of Object.entries(values)) {
    env = env.replace(new RegExp(`^${key}=$`, "m"), `${key}=${value}`);
  }
  writeFileSync(".env", env, { mode: 0o600 });
  console.log("Created .env");
}

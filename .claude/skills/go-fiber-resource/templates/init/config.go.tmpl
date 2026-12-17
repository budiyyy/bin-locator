package config

import (
	"os"
	"strconv"

	"github.com/joho/godotenv"
)

// Config berisi konfigurasi backend (docs/tech.md §3.4). Semua punya nilai default.
type Config struct {
	Port              string
	DBFile            string
	SessionTTLHours   int
	SeedAdminPassword string
}

// Load membaca .env (bila ada) lalu environment variable.
func Load() Config {
	_ = godotenv.Load() // .env opsional
	return Config{
		Port:              getenv("PORT", "3000"),
		DBFile:            getenv("DB_FILE", "./data/bin-locator.db"),
		SessionTTLHours:   getenvInt("SESSION_TTL_HOURS", 168),
		SeedAdminPassword: getenv("SEED_ADMIN_PASSWORD", "admin123"),
	}
}

func getenv(key, def string) string {
	if v, ok := os.LookupEnv(key); ok && v != "" {
		return v
	}
	return def
}

func getenvInt(key string, def int) int {
	if n, err := strconv.Atoi(getenv(key, "")); err == nil && n > 0 {
		return n
	}
	return def
}

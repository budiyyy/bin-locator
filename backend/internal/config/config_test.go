package config

import "testing"

func TestLoadDefault(t *testing.T) {
	for _, k := range []string{"PORT", "DB_FILE", "SESSION_TTL_HOURS", "SEED_ADMIN_PASSWORD"} {
		t.Setenv(k, "")
	}
	c := Load()
	if c.Port != "3000" || c.DBFile != "./data/bin-locator.db" || c.SessionTTLHours != 168 {
		t.Fatalf("default salah: %+v", c)
	}
}

func TestLoadOverride(t *testing.T) {
	t.Setenv("PORT", "8080")
	t.Setenv("SESSION_TTL_HOURS", "12")
	c := Load()
	if c.Port != "8080" || c.SessionTTLHours != 12 {
		t.Fatalf("override tidak terbaca: %+v", c)
	}
}

func TestLoadAngkaTidakValidPakaiDefault(t *testing.T) {
	t.Setenv("SESSION_TTL_HOURS", "abc")
	if got := Load().SessionTTLHours; got != 168 {
		t.Fatalf("ingin 168, dapat %d", got)
	}
}

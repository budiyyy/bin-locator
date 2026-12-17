package main

import (
	"context"
	"errors"
	"fmt"
	"strings"
	"testing"
	"time"

	"bin-locator/backend/internal/adapter/security"
	"bin-locator/backend/internal/adapter/sqlite"
	"bin-locator/backend/internal/domain"
)

func openMemDB(t *testing.T) *sqlite.DB {
	t.Helper()
	db, err := sqlite.Open(":memory:")
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = db.Close() })
	return db
}

// AC-F1-11: password (termasuk password seed admin & picker) tidak pernah ditulis ke log saat start.
func TestAC_F1_11_StartupLogTanpaPassword(t *testing.T) {
	db := openMemDB(t)
	var logs []string
	logf := func(v ...any) { logs = append(logs, fmt.Sprint(v...)) }
	hasher := security.BcryptHasher{Cost: 4}
	const adminPassword = "RahasiaAdmin-xyz"

	if err := prepareDB(context.Background(), db, hasher.Hash, adminPassword, time.Now().UTC(), logf); err != nil {
		t.Fatal(err)
	}
	if len(logs) == 0 {
		t.Fatal("database baru seharusnya mencatat log seed")
	}
	for _, l := range logs {
		for _, secret := range []string{adminPassword, "picker123", "admin123"} {
			if strings.Contains(l, secret) {
				t.Fatalf("log memuat password %q: %s", secret, l)
			}
		}
	}

	// Start kedua (database sudah berisi) tidak seed ulang dan tidak mencatat log seed.
	logs = nil
	if err := prepareDB(context.Background(), db, hasher.Hash, adminPassword, time.Now().UTC(), logf); err != nil {
		t.Fatal(err)
	}
	if len(logs) != 0 {
		t.Fatalf("start kedua tidak boleh seed ulang: %v", logs)
	}
}

// AC-F1-12: saat backend dijalankan, sesi kedaluwarsa dihapus; sesi yang masih berlaku tetap ada.
func TestAC_F1_12_StartupMenghapusSesiKedaluwarsa(t *testing.T) {
	db := openMemDB(t)
	ctx := context.Background()
	hasher := security.BcryptHasher{Cost: 4}
	now := time.Date(2026, 12, 17, 8, 0, 0, 0, time.UTC)
	noLog := func(...any) {}

	if err := prepareDB(ctx, db, hasher.Hash, "admin123", now, noLog); err != nil {
		t.Fatal(err)
	}
	admin, err := sqlite.NewUserRepo(db).FindByUsername(ctx, "admin")
	if err != nil {
		t.Fatal(err)
	}
	sessions := sqlite.NewSessionRepo(db)
	expired := domain.Session{TokenHash: "kedaluwarsa", UserID: admin.ID, CreatedAt: now.Add(-200 * time.Hour), ExpiresAt: now.Add(-time.Hour)}
	valid := domain.Session{TokenHash: "masih-berlaku", UserID: admin.ID, CreatedAt: now, ExpiresAt: now.Add(time.Hour)}
	for _, s := range []domain.Session{expired, valid} {
		if err := sessions.Create(ctx, s); err != nil {
			t.Fatal(err)
		}
	}

	// "Restart" backend.
	if err := prepareDB(ctx, db, hasher.Hash, "admin123", now, noLog); err != nil {
		t.Fatal(err)
	}
	if _, err := sessions.FindByTokenHash(ctx, expired.TokenHash); !errors.Is(err, domain.ErrNoRecord) {
		t.Fatalf("sesi kedaluwarsa seharusnya terhapus saat start, err=%v", err)
	}
	if _, err := sessions.FindByTokenHash(ctx, valid.TokenHash); err != nil {
		t.Fatalf("sesi yang masih berlaku tidak boleh terhapus: %v", err)
	}
}

package main

import (
	"context"
	"fmt"
	"log"
	"os"
	"path/filepath"
	"time"

	"github.com/gofiber/fiber/v2"
	"github.com/gofiber/fiber/v2/middleware/limiter"
	"github.com/gofiber/fiber/v2/middleware/logger"
	"github.com/gofiber/fiber/v2/middleware/recover"

	"bin-locator/backend/internal/adapter/httpapi"
	"bin-locator/backend/internal/adapter/security"
	"bin-locator/backend/internal/adapter/sqlite"
	"bin-locator/backend/internal/config"
	"bin-locator/backend/internal/usecase"
)

func main() {
	if err := run(); err != nil {
		log.Fatal(err)
	}
}

func run() error {
	cfg := config.Load()
	if err := os.MkdirAll(filepath.Dir(cfg.DBFile), 0o755); err != nil {
		return fmt.Errorf("buat folder database: %w", err)
	}
	db, err := sqlite.Open(cfg.DBFile)
	if err != nil {
		return err
	}
	defer db.Close()
	if err := prepareDB(context.Background(), db, security.NewBcryptHasher().Hash, cfg.SeedAdminPassword, usecase.SystemClock{}.Now(), log.Println); err != nil {
		return err
	}

	app := newApp(db, appOptions{
		sessionTTL:   time.Duration(cfg.SessionTTLHours) * time.Hour,
		hasher:       security.NewBcryptHasher(),
		loginLimit:   10,
		enableLogger: true,
	})
	return app.Listen(":" + cfg.Port)
}

// seedLogMessage dicatat saat database baru di-seed. Tidak memuat password apa pun,
// karena password tidak boleh ditulis ke log (AC-F1-11); akun contoh ada di docs/tech.md §3.5.
const seedLogMessage = "database baru: data contoh dibuat (akun admin & picker, lihat docs/tech.md §3.5)"

// prepareDB menjalankan langkah startup database: migrasi, hapus sesi kedaluwarsa
// (AC-F1-12), lalu seed data contoh bila database masih kosong (docs/tech.md §3.5).
func prepareDB(ctx context.Context, db *sqlite.DB, hash func(string) (string, error), adminPassword string, now time.Time, logf func(...any)) error {
	if err := db.Migrate(ctx); err != nil {
		return err
	}
	if err := sqlite.NewSessionRepo(db).DeleteExpired(ctx, now); err != nil {
		return err
	}
	seeded, err := db.Seed(ctx, hash, adminPassword, now)
	if err != nil {
		return fmt.Errorf("seed: %w", err)
	}
	if seeded {
		logf(seedLogMessage)
	}
	return nil
}

// appOptions berisi bagian yang berbeda antara produksi dan test.
type appOptions struct {
	sessionTTL   time.Duration
	hasher       usecase.PasswordHasher
	loginLimit   int // percobaan login per menit per IP (tech.md §3.6)
	enableLogger bool
}

// newApp adalah composition root: merakit adapter → use case → handler.
// Dipakai juga oleh test end-to-end (main_test.go) dengan SQLite :memory:.
func newApp(db *sqlite.DB, opt appOptions) *fiber.App {
	app := fiber.New(fiber.Config{ErrorHandler: httpapi.ErrorHandler, AppName: "bin-locator"})
	app.Use(recover.New())
	if opt.enableLogger {
		// Format default logger tidak mencatat header maupun body, jadi token & password tidak masuk log.
		app.Use(logger.New())
	}

	clock := usecase.SystemClock{}
	tokens := security.TokenGenerator{}

	// adapter sqlite
	users, sessions := sqlite.NewUserRepo(db), sqlite.NewSessionRepo(db)
	zones, racks, items := sqlite.NewZoneRepo(db), sqlite.NewRackRepo(db), sqlite.NewItemRepo(db)

	// use case
	authSvc := usecase.NewAuthService(users, sessions, opt.hasher, tokens, clock, opt.sessionTTL)
	userSvc := usecase.NewUserService(users, sessions, opt.hasher, db, clock)
	zoneSvc := usecase.NewZoneService(zones, racks, db, clock)
	rackSvc := usecase.NewRackService(racks, zones, db, clock)
	itemSvc := usecase.NewItemService(items, racks, db, clock)
	mapSvc := usecase.NewMapService(zones, racks)

	// http
	api := app.Group("/api/v1")
	api.Get("/health", httpapi.Health)

	guards := httpapi.Guards{Auth: httpapi.RequireAuth(authSvc), Admin: httpapi.RequireAdmin()}
	loginLimiter := limiter.New(limiter.Config{
		Max:          opt.loginLimit,
		Expiration:   time.Minute,
		LimitReached: func(*fiber.Ctx) error { return fiber.ErrTooManyRequests },
	})

	// scaffold:wire — wiring resource ditambahkan di bawah baris ini (lihat output scaffold.py).
	httpapi.NewAuthHandler(authSvc, loginLimiter).Register(api, guards)
	httpapi.NewItemHandler(itemSvc).Register(api, guards)
	httpapi.NewMapHandler(mapSvc).Register(api, guards)
	httpapi.NewZoneHandler(zoneSvc).Register(api, guards)
	httpapi.NewRackHandler(rackSvc).Register(api, guards)
	httpapi.NewUserHandler(userSvc).Register(api, guards)

	return app
}

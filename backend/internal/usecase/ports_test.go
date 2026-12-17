package usecase

import (
	"errors"
	"fmt"
	"testing"
	"time"

	"bin-locator/backend/internal/domain"
)

// testNow adalah waktu tetap untuk semua test use case.
var testNow = time.Date(2026, 12, 16, 8, 30, 0, 0, time.UTC)

// fixedClock adalah Clock untuk test.
type fixedClock struct{ t time.Time }

func (c fixedClock) Now() time.Time { return c.t }

func TestNotFoundIf(t *testing.T) {
	err := notFoundIf(fmt.Errorf("repo: %w", domain.ErrNoRecord), "Barang tidak ditemukan")
	var de *domain.Error
	if !errors.As(err, &de) || de.Code != domain.CodeNotFound || de.Message != "Barang tidak ditemukan" {
		t.Fatalf("dapat %v", err)
	}

	other := errors.New("disk penuh")
	if got := notFoundIf(other, "x"); !errors.Is(got, other) {
		t.Fatalf("error lain harus diteruskan, dapat %v", got)
	}

	if notFoundIf(nil, "x") != nil {
		t.Fatal("nil harus tetap nil")
	}
}

func TestSystemClockUTC(t *testing.T) {
	if loc := (SystemClock{}).Now().Location(); loc != time.UTC {
		t.Fatalf("ingin UTC, dapat %v", loc)
	}
}

package domain

import (
	"errors"
	"fmt"
	"testing"
)

func TestFieldErrors(t *testing.T) {
	t.Run("kosong menghasilkan nil", func(t *testing.T) {
		if err := (FieldErrors{}).Err(); err != nil {
			t.Fatalf("ingin nil, dapat %v", err)
		}
	})

	t.Run("pesan pertama per field dipertahankan", func(t *testing.T) {
		f := FieldErrors{}
		f.Add("name", "Nama wajib diisi")
		f.Add("name", "pesan kedua")
		var de *Error
		if !errors.As(f.Err(), &de) {
			t.Fatal("ingin *Error")
		}
		if de.Code != CodeValidation || de.Fields["name"] != "Nama wajib diisi" {
			t.Fatalf("dapat %+v", de)
		}
	})
}

func TestCodeOf(t *testing.T) {
	wrapped := fmt.Errorf("lapisan: %w", NotFound("Barang tidak ditemukan"))
	if got := CodeOf(wrapped); got != CodeNotFound {
		t.Fatalf("ingin %s, dapat %s", CodeNotFound, got)
	}
	if got := CodeOf(errors.New("lain")); got != "" {
		t.Fatalf("ingin kosong, dapat %s", got)
	}
}

func TestDuplicateMenandaiField(t *testing.T) {
	err := Duplicate("sku", "SKU sudah dipakai")
	if err.Code != CodeDuplicate || err.Fields["sku"] != "SKU sudah dipakai" {
		t.Fatalf("dapat %+v", err)
	}
}

package domain

import (
	"errors"
	"testing"
)

// wantFieldErr memastikan err adalah VALIDATION_ERROR dengan pesan di field.
func wantFieldErr(t *testing.T, err error, field string) {
	t.Helper()
	var de *Error
	if !errors.As(err, &de) || de.Code != CodeValidation {
		t.Fatalf("ingin VALIDATION_ERROR, dapat %v", err)
	}
	if _, ok := de.Fields[field]; !ok {
		t.Fatalf("ingin error di field %q, dapat %v", field, de.Fields)
	}
}

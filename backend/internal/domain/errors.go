package domain

import (
	"errors"
	"fmt"
)

// Code adalah kode error yang dikirim ke klien (docs/api-contract.md §2.4).
type Code string

const (
	CodeValidation         Code = "VALIDATION_ERROR"
	CodeUnauthenticated    Code = "UNAUTHENTICATED"
	CodeInvalidCredentials Code = "INVALID_CREDENTIALS"
	CodeAccountInactive    Code = "ACCOUNT_INACTIVE"
	CodeForbidden          Code = "FORBIDDEN"
	CodeNotFound           Code = "NOT_FOUND"
	CodeDuplicate          Code = "DUPLICATE"
	CodeInUse              Code = "IN_USE"
	CodeGridConflict       Code = "GRID_CONFLICT"
	CodeLastAdmin          Code = "LAST_ADMIN"
	CodeSelfChange         Code = "SELF_CHANGE"
)

// ErrNoRecord dikembalikan repository bila baris yang dicari tidak ada.
// Use case mengubahnya menjadi NotFound dengan pesan yang sesuai.
var ErrNoRecord = errors.New("record tidak ditemukan")

// Error adalah error bisnis. Message selalu Bahasa Indonesia dan aman ditampilkan ke pengguna.
type Error struct {
	Code    Code
	Message string
	Fields  map[string]string
}

func (e *Error) Error() string { return fmt.Sprintf("%s: %s", e.Code, e.Message) }

// NewError membuat error domain dengan kode apa pun.
func NewError(code Code, message string) *Error {
	return &Error{Code: code, Message: message}
}

// Validation membuat VALIDATION_ERROR dengan pesan per field.
func Validation(fields map[string]string) *Error {
	return &Error{Code: CodeValidation, Message: "Data tidak valid", Fields: fields}
}

// NotFound membuat NOT_FOUND, mis. NotFound("Barang tidak ditemukan").
func NotFound(message string) *Error { return NewError(CodeNotFound, message) }

// Duplicate membuat DUPLICATE dan menandai field yang bentrok.
func Duplicate(field, message string) *Error {
	return &Error{Code: CodeDuplicate, Message: message, Fields: map[string]string{field: message}}
}

// InUse membuat IN_USE (data masih dipakai sehingga tidak bisa dihapus).
func InUse(message string) *Error { return NewError(CodeInUse, message) }

// Conflict membuat error 409 lain: GRID_CONFLICT, LAST_ADMIN, SELF_CHANGE.
func Conflict(code Code, message string) *Error { return NewError(code, message) }

// CodeOf mengembalikan kode error domain, atau "" bila err bukan error domain.
func CodeOf(err error) Code {
	var e *Error
	if errors.As(err, &e) {
		return e.Code
	}
	return ""
}

// FieldErrors mengumpulkan pesan error per field saat validasi. Pesan pertama per field yang dipakai.
type FieldErrors map[string]string

// Add mencatat pesan untuk field bila field itu belum punya pesan.
func (f FieldErrors) Add(field, message string) {
	if _, exists := f[field]; !exists {
		f[field] = message
	}
}

// Err mengembalikan VALIDATION_ERROR bila ada pesan, atau nil.
func (f FieldErrors) Err() error {
	if len(f) == 0 {
		return nil
	}
	return Validation(map[string]string(f))
}

// FieldError membuat VALIDATION_ERROR untuk satu penyebab: message dipakai sebagai pesan utama dan
// pesan field, mis. FieldError("rack_id", "Rak tidak ditemukan").
func FieldError(field, message string) *Error {
	return &Error{Code: CodeValidation, Message: message, Fields: map[string]string{field: message}}
}

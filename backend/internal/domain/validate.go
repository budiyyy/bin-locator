package domain

import (
	"strconv"
	"strings"
	"unicode"
	"unicode/utf8"
)

// checkText memvalidasi panjang teks (dalam karakter) dan mencatat pesan ke errs.
func checkText(errs FieldErrors, field, label, value string, maxLen int) {
	switch n := utf8.RuneCountInString(value); {
	case n == 0:
		errs.Add(field, label+" wajib diisi")
	case n > maxLen:
		errs.Add(field, label+" maksimal "+strconv.Itoa(maxLen)+" karakter")
	}
}

// checkNoSpace menolak teks yang mengandung spasi/whitespace.
func checkNoSpace(errs FieldErrors, field, label, value string) {
	if strings.IndexFunc(value, unicode.IsSpace) >= 0 {
		errs.Add(field, label+" tidak boleh mengandung spasi")
	}
}

// isUpperAlnum memeriksa teks hanya berisi A-Z dan 0-9.
func isUpperAlnum(s string) bool {
	for _, r := range s {
		if (r < 'A' || r > 'Z') && (r < '0' || r > '9') {
			return false
		}
	}
	return true
}

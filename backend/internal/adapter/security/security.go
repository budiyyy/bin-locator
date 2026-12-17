// Package security berisi implementasi port PasswordHasher dan TokenGenerator (docs/tech.md §3.6).
package security

import (
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"

	"golang.org/x/crypto/bcrypt"
)

// BcryptCost sesuai docs/tech.md §3.1.
const BcryptCost = 10

// BcryptHasher mengimplementasikan usecase.PasswordHasher dengan bcrypt.
type BcryptHasher struct{ Cost int }

// NewBcryptHasher membuat hasher dengan cost 10.
func NewBcryptHasher() BcryptHasher { return BcryptHasher{Cost: BcryptCost} }

// Hash membuat hash bcrypt dari password.
func (h BcryptHasher) Hash(password string) (string, error) {
	b, err := bcrypt.GenerateFromPassword([]byte(password), h.Cost)
	return string(b), err
}

// Matches bernilai true bila password cocok dengan hash.
func (h BcryptHasher) Matches(hash, password string) bool {
	return bcrypt.CompareHashAndPassword([]byte(hash), []byte(password)) == nil
}

// TokenGenerator mengimplementasikan usecase.TokenGenerator: 32 byte acak (base64url), hash SHA-256 hex.
type TokenGenerator struct{}

// Generate membuat token acak dan hash-nya.
func (TokenGenerator) Generate() (string, string, error) {
	b := make([]byte, 32)
	if _, err := rand.Read(b); err != nil {
		return "", "", err
	}
	token := base64.RawURLEncoding.EncodeToString(b)
	return token, TokenGenerator{}.Hash(token), nil
}

// Hash menghitung SHA-256 (hex) dari token.
func (TokenGenerator) Hash(token string) string {
	sum := sha256.Sum256([]byte(token))
	return hex.EncodeToString(sum[:])
}

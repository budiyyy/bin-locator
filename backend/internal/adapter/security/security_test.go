package security

import "testing"

func TestBcryptHasher(t *testing.T) {
	h := BcryptHasher{Cost: 4} // cost rendah supaya test cepat
	hash, err := h.Hash("rahasia123")
	if err != nil || hash == "rahasia123" {
		t.Fatalf("hash tidak boleh sama dengan password: %q %v", hash, err)
	}
	if !h.Matches(hash, "rahasia123") || h.Matches(hash, "salah") {
		t.Fatal("Matches salah")
	}
	if NewBcryptHasher().Cost != 10 {
		t.Fatal("cost default harus 10")
	}
}

func TestTokenGenerator(t *testing.T) {
	g := TokenGenerator{}
	tok, hash, err := g.Generate()
	if err != nil || len(tok) != 43 || len(hash) != 64 {
		t.Fatalf("token %q (%d) hash %q (%d), %v", tok, len(tok), hash, len(hash), err)
	}
	if g.Hash(tok) != hash {
		t.Fatal("Hash harus konsisten dengan Generate")
	}
	tok2, _, _ := g.Generate()
	if tok == tok2 {
		t.Fatal("token harus acak")
	}
}

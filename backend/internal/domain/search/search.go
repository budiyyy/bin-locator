// Package search berisi pencarian fuzzy murni untuk F2 (docs/tech.md §3.7). Hanya library standar.
package search

import (
	"strings"
	"unicode"
)

var accents = strings.NewReplacer(
	"á", "a", "à", "a", "â", "a", "ä", "a", "ã", "a", "å", "a",
	"é", "e", "è", "e", "ê", "e", "ë", "e",
	"í", "i", "ì", "i", "î", "i", "ï", "i",
	"ó", "o", "ò", "o", "ô", "o", "ö", "o", "õ", "o",
	"ú", "u", "ù", "u", "û", "u", "ü", "u",
	"ñ", "n", "ç", "c",
)

// Normalize: huruf kecil, tanpa aksen, tanda baca menjadi spasi, spasi dirapikan.
func Normalize(s string) string {
	s = accents.Replace(strings.ToLower(s))
	var b strings.Builder
	for _, r := range s {
		if unicode.IsLetter(r) || unicode.IsDigit(r) {
			b.WriteRune(r)
		} else {
			b.WriteRune(' ')
		}
	}
	return strings.Join(strings.Fields(b.String()), " ")
}

// Score memberi skor 0–100 kecocokan query dengan SKU dan nama barang:
//
//	100 SKU sama persis · 90 SKU/nama diawali query · 80 query substring SKU/nama ·
//	60+bonus setiap kata query cocok (awalan/substring) dengan kata nama/SKU ·
//	40 − jarak×10 bila ada salah ketik dalam toleransi · 0 tidak cocok.
//
// Query harus sudah dinormalisasi (Normalize).
func Score(query, sku, name string) int {
	if query == "" {
		return 0
	}
	s, n := Normalize(sku), Normalize(name)
	switch {
	case s == query:
		return 100
	case strings.HasPrefix(s, query) || strings.HasPrefix(n, query):
		return 90
	case strings.Contains(s, query) || strings.Contains(n, query):
		return 80
	}

	words := strings.Fields(n + " " + s)
	maxDist, prefixHits := 0, 0
	for _, q := range strings.Fields(query) {
		best := -1 // 0 = cocok awalan/substring; >0 = jarak salah ketik
		for _, w := range words {
			if strings.HasPrefix(w, q) {
				best = 0
				prefixHits++
				break
			}
			if strings.Contains(w, q) {
				best = 0
				continue
			}
			if d := typoDistance(q, w); d > 0 && (best < 0 || d < best) {
				best = d
			}
		}
		if best < 0 {
			return 0
		}
		maxDist = max(maxDist, best)
	}
	if maxDist == 0 {
		return 60 + min(prefixHits*2, 10)
	}
	return 40 - maxDist*10
}

// typoDistance mengembalikan jarak Levenshtein bila dalam toleransi (≤1 untuk kata 4–6 huruf,
// ≤2 untuk kata ≥7 huruf; kata ≤3 huruf tidak ditoleransi), atau 0 bila di luar toleransi.
// Kata yang lebih panjang dibandingkan dengan awalannya, supaya ketikan yang belum selesai tetap cocok.
func typoDistance(q, w string) int {
	n := len([]rune(q))
	var tol int
	switch {
	case n <= 3:
		return 0
	case n <= 6:
		tol = 1
	default:
		tol = 2
	}
	d := Levenshtein(q, w)
	if wr := []rune(w); len(wr) > n+tol {
		d = min(d, Levenshtein(q, string(wr[:n])))
	}
	if d >= 1 && d <= tol {
		return d
	}
	return 0
}

// Levenshtein menghitung jarak edit (sisip, hapus, ganti) antara a dan b, per rune.
func Levenshtein(a, b string) int {
	ra, rb := []rune(a), []rune(b)
	prev := make([]int, len(rb)+1)
	cur := make([]int, len(rb)+1)
	for j := range prev {
		prev[j] = j
	}
	for i := 1; i <= len(ra); i++ {
		cur[0] = i
		for j := 1; j <= len(rb); j++ {
			cost := 1
			if ra[i-1] == rb[j-1] {
				cost = 0
			}
			cur[j] = min(prev[j]+1, cur[j-1]+1, prev[j-1]+cost)
		}
		prev, cur = cur, prev
	}
	return prev[len(rb)]
}

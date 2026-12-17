package search

import "testing"

func TestNormalize(t *testing.T) {
	if got := Normalize("  Mi-Instan  GORÉNG, 85g "); got != "mi instan goreng 85g" {
		t.Fatalf("dapat %q", got)
	}
}

func TestLevenshtein(t *testing.T) {
	cases := []struct {
		a, b string
		want int
	}{{"", "abc", 3}, {"instn", "instan", 1}, {"goreng", "goreng", 0}, {"kitten", "sitting", 3}}
	for _, c := range cases {
		if got := Levenshtein(c.a, c.b); got != c.want {
			t.Fatalf("Levenshtein(%q,%q) ingin %d, dapat %d", c.a, c.b, c.want, got)
		}
	}
}

func TestScore(t *testing.T) {
	const sku, name = "MKN-0012", "Mi Instan Goreng 85g"
	cases := []struct {
		label, q string
		want     int
	}{
		{"SKU persis (AC-F2-02)", "mkn 0012", 100},
		{"awalan nama", "mi instan", 90},
		{"awalan SKU (AC-F2-04)", "mkn 00", 90},
		{"substring nama (AC-F2-04)", "goreng", 80},
		{"tiap kata cocok", "goreng mi", 64},
		{"salah ketik 1 (AC-F2-05)", "mi instn goreng", 30},
		{"tidak cocok", "sabun", 0},
		{"kata pendek tidak ditoleransi", "mu", 0},
	}
	for _, c := range cases {
		t.Run(c.label, func(t *testing.T) {
			if got := Score(Normalize(c.q), sku, name); got != c.want {
				t.Fatalf("Score(%q) ingin %d, dapat %d", c.q, c.want, got)
			}
		})
	}
}

func TestScoreTidakPekaHurufBesar(t *testing.T) {
	if Score(Normalize("MI INSTAN"), "X", "Mi Instan Goreng") != Score(Normalize("mi instan"), "X", "Mi Instan Goreng") {
		t.Fatal("skor harus sama untuk huruf besar/kecil (AC-F2-03)")
	}
}

func TestTypoDistanceToleransi(t *testing.T) {
	if typoDistance("kopi", "kopo") != 1 {
		t.Fatal("4 huruf boleh 1")
	}
	if typoDistance("kopi", "kapo") != 0 {
		t.Fatal("4 huruf tidak boleh 2")
	}
	if typoDistance("minumen", "minuman") != 1 || typoDistance("mnumen", "minuman") != 0 {
		t.Fatal("toleransi panjang kata salah")
	}
	if typoDistance("deterjn", "deterjen") != 1 {
		t.Fatal("7 huruf boleh ≤2")
	}
}

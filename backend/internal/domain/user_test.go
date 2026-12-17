package domain

import (
	"strings"
	"testing"
)

func TestNewUserInputClean(t *testing.T) {
	got, err := NewUserInput{Username: " Picker01 ", Name: " Siti ", Password: "rahasia123", Role: "picker"}.Clean()
	if err != nil || got.Username != "picker01" || got.Name != "Siti" {
		t.Fatalf("dapat %+v, %v", got, err)
	}

	invalid := []struct {
		name  string
		in    NewUserInput
		field string
	}{
		{"username pendek", NewUserInput{Username: "ab", Name: "x", Password: "rahasia123", Role: "picker"}, "username"},
		{"username simbol", NewUserInput{Username: "pick er", Name: "x", Password: "rahasia123", Role: "picker"}, "username"},
		{"username > 30", NewUserInput{Username: strings.Repeat("a", 31), Name: "x", Password: "rahasia123", Role: "picker"}, "username"},
		{"nama kosong", NewUserInput{Username: "abc", Password: "rahasia123", Role: "picker"}, "name"},
		{"password pendek", NewUserInput{Username: "abc", Name: "x", Password: "1234567", Role: "picker"}, "password"},
		{"password > 72", NewUserInput{Username: "abc", Name: "x", Password: strings.Repeat("a", 73), Role: "picker"}, "password"},
		{"peran salah", NewUserInput{Username: "abc", Name: "x", Password: "rahasia123", Role: "boss"}, "role"},
	}
	for _, tt := range invalid {
		t.Run(tt.name, func(t *testing.T) {
			_, err := tt.in.Clean()
			wantFieldErr(t, err, tt.field)
		})
	}
}

func TestUpdateUserInputClean(t *testing.T) {
	if _, err := (UpdateUserInput{Name: "Siti", Role: RoleAdmin, Password: nil}).Clean(); err != nil {
		t.Fatalf("password nil harus valid, dapat %v", err)
	}
	short := "123"
	_, err := UpdateUserInput{Name: "Siti", Role: RoleAdmin, Password: &short}.Clean()
	wantFieldErr(t, err, "password")
	_, err = UpdateUserInput{Name: "", Role: RoleAdmin}.Clean()
	wantFieldErr(t, err, "name")
}

func TestLoginInputClean(t *testing.T) {
	_, err := LoginInput{Username: "  ", Password: "x"}.Clean()
	wantFieldErr(t, err, "username")
	_, err = LoginInput{Username: "admin"}.Clean()
	wantFieldErr(t, err, "password")
}

func TestUserIsActiveAdmin(t *testing.T) {
	if !(User{Role: RoleAdmin, IsActive: true}).IsActiveAdmin() || (User{Role: RoleAdmin}).IsActiveAdmin() {
		t.Fatal("IsActiveAdmin salah")
	}
}

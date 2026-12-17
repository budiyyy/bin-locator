package httpapi

import "bin-locator/backend/internal/domain"

// Objek bersama api-contract.md §2.5.

type zoneRefResponse struct {
	ID   int64  `json:"id"`
	Code string `json:"code"`
	Name string `json:"name"`
}

type rackRefResponse struct {
	ID   int64  `json:"id"`
	Code string `json:"code"`
}

type locationResponse struct {
	Code  string          `json:"code"`
	Zone  zoneRefResponse `json:"zone"`
	Rack  rackRefResponse `json:"rack"`
	Level int             `json:"level"`
}

func toZoneRefResponse(z domain.ZoneRef) zoneRefResponse {
	return zoneRefResponse{ID: z.ID, Code: z.Code, Name: z.Name}
}

func toLocationResponse(l domain.Location) locationResponse {
	return locationResponse{
		Code:  l.Code(),
		Zone:  toZoneRefResponse(l.Zone),
		Rack:  rackRefResponse{ID: l.Rack.ID, Code: l.Rack.Code},
		Level: l.Level,
	}
}

// userResponse adalah objek User; password_hash tidak pernah dikirim (AC-F1-11).
type userResponse struct {
	ID        int64  `json:"id"`
	Username  string `json:"username"`
	Name      string `json:"name"`
	Role      string `json:"role"`
	IsActive  bool   `json:"is_active"`
	CreatedAt string `json:"created_at"`
	UpdatedAt string `json:"updated_at"`
}

func toUserResponse(u domain.User) userResponse {
	return userResponse{
		ID: u.ID, Username: u.Username, Name: u.Name, Role: string(u.Role), IsActive: u.IsActive,
		CreatedAt: formatTime(u.CreatedAt), UpdatedAt: formatTime(u.UpdatedAt),
	}
}

// mapSlice memetakan slice entitas ke slice DTO; hasil kosong tetap [] di JSON.
func mapSlice[T, R any](xs []T, f func(T) R) []R {
	out := make([]R, 0, len(xs))
	for _, x := range xs {
		out = append(out, f(x))
	}
	return out
}

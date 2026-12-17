package httpapi

import (
	"context"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// MapUseCase adalah kebutuhan handler denah; dipenuhi *usecase.MapService.
type MapUseCase interface {
	Get(ctx context.Context) (domain.MapLayout, error)
}

type mapRackResponse struct {
	ID    int64  `json:"id"`
	Code  string `json:"code"`
	GridX int    `json:"grid_x"`
	GridY int    `json:"grid_y"`
}

type mapZoneResponse struct {
	ID    int64             `json:"id"`
	Code  string            `json:"code"`
	Name  string            `json:"name"`
	GridX int               `json:"grid_x"`
	GridY int               `json:"grid_y"`
	GridW int               `json:"grid_w"`
	GridH int               `json:"grid_h"`
	Racks []mapRackResponse `json:"racks"`
}

type mapResponse struct {
	Grid  gridSize          `json:"grid"`
	Zones []mapZoneResponse `json:"zones"`
}

type gridSize struct {
	Cols int `json:"cols"`
	Rows int `json:"rows"`
}

func toMapResponse(m domain.MapLayout) mapResponse {
	return mapResponse{
		Grid: gridSize{Cols: m.Cols, Rows: m.Rows},
		Zones: mapSlice(m.Zones, func(z domain.MapZone) mapZoneResponse {
			return mapZoneResponse{
				ID: z.ID, Code: z.Code, Name: z.Name, GridX: z.Area.X, GridY: z.Area.Y, GridW: z.Area.W, GridH: z.Area.H,
				Racks: mapSlice(z.Racks, func(r domain.MapRack) mapRackResponse {
					return mapRackResponse{ID: r.ID, Code: r.Code, GridX: r.X, GridY: r.Y}
				}),
			}
		}),
	}
}

// MapHandler menangani GET /map (F5).
type MapHandler struct {
	uc MapUseCase
}

// NewMapHandler membuat MapHandler.
func NewMapHandler(uc MapUseCase) *MapHandler { return &MapHandler{uc: uc} }

// Register memasang GET /map (login).
func (h *MapHandler) Register(r fiber.Router, g Guards) {
	r.Get("/map", g.login(h.get)...)
}

func (h *MapHandler) get(c *fiber.Ctx) error {
	m, err := h.uc.Get(c.UserContext())
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, toMapResponse(m))
}

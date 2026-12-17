package httpapi

import (
	"context"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// ZoneUseCase adalah kebutuhan handler zona; dipenuhi *usecase.ZoneService.
type ZoneUseCase interface {
	List(ctx context.Context) ([]domain.Zone, error)
	Create(ctx context.Context, in domain.ZoneInput) (domain.Zone, error)
	Update(ctx context.Context, id int64, in domain.ZoneInput) (domain.Zone, error)
	Delete(ctx context.Context, id int64) error
}

// zoneRequest adalah body POST/PUT /zones.
type zoneRequest struct {
	Code  string `json:"code"`
	Name  string `json:"name"`
	GridX int    `json:"grid_x"`
	GridY int    `json:"grid_y"`
	GridW int    `json:"grid_w"`
	GridH int    `json:"grid_h"`
}

func (r zoneRequest) toInput() domain.ZoneInput {
	return domain.ZoneInput{Code: r.Code, Name: r.Name, Area: domain.GridArea{X: r.GridX, Y: r.GridY, W: r.GridW, H: r.GridH}}
}

// zoneResponse adalah objek Zone admin (api-contract.md §7).
type zoneResponse struct {
	ID        int64  `json:"id"`
	Code      string `json:"code"`
	Name      string `json:"name"`
	GridX     int    `json:"grid_x"`
	GridY     int    `json:"grid_y"`
	GridW     int    `json:"grid_w"`
	GridH     int    `json:"grid_h"`
	RackCount int    `json:"rack_count"`
	CreatedAt string `json:"created_at"`
	UpdatedAt string `json:"updated_at"`
}

func toZoneResponse(z domain.Zone) zoneResponse {
	return zoneResponse{
		ID: z.ID, Code: z.Code, Name: z.Name,
		GridX: z.Area.X, GridY: z.Area.Y, GridW: z.Area.W, GridH: z.Area.H,
		RackCount: z.RackCount, CreatedAt: formatTime(z.CreatedAt), UpdatedAt: formatTime(z.UpdatedAt),
	}
}

const zoneNotFoundMsg = "Zona tidak ditemukan"

// ZoneHandler menangani /zones (F7, admin).
type ZoneHandler struct {
	uc ZoneUseCase
}

// NewZoneHandler membuat ZoneHandler.
func NewZoneHandler(uc ZoneUseCase) *ZoneHandler { return &ZoneHandler{uc: uc} }

// Register memasang route /zones (admin).
func (h *ZoneHandler) Register(r fiber.Router, g Guards) {
	r.Get("/zones", g.admin(h.list)...)
	r.Post("/zones", g.admin(h.create)...)
	r.Put("/zones/:id", g.admin(h.update)...)
	r.Delete("/zones/:id", g.admin(h.delete)...)
}

func (h *ZoneHandler) list(c *fiber.Ctx) error {
	zs, err := h.uc.List(c.UserContext())
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, mapSlice(zs, toZoneResponse))
}

func (h *ZoneHandler) create(c *fiber.Ctx) error {
	var req zoneRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	z, err := h.uc.Create(c.UserContext(), req.toInput())
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusCreated, toZoneResponse(z))
}

func (h *ZoneHandler) update(c *fiber.Ctx) error {
	id, err := paramID(c, zoneNotFoundMsg)
	if err != nil {
		return err
	}
	var req zoneRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	z, err := h.uc.Update(c.UserContext(), id, req.toInput())
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, toZoneResponse(z))
}

func (h *ZoneHandler) delete(c *fiber.Ctx) error {
	id, err := paramID(c, zoneNotFoundMsg)
	if err != nil {
		return err
	}
	if err := h.uc.Delete(c.UserContext(), id); err != nil {
		return err
	}
	return c.SendStatus(fiber.StatusNoContent)
}

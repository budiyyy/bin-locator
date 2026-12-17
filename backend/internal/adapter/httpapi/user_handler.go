package httpapi

import (
	"context"
	"strings"

	"github.com/gofiber/fiber/v2"

	"bin-locator/backend/internal/domain"
)

// UserUseCase adalah kebutuhan handler pengguna; dipenuhi *usecase.UserService.
type UserUseCase interface {
	List(ctx context.Context, isActive *bool) ([]domain.User, error)
	Create(ctx context.Context, in domain.NewUserInput) (domain.User, error)
	Update(ctx context.Context, actor domain.User, id int64, in domain.UpdateUserInput) (domain.User, error)
}

// userCreateRequest adalah body POST /users.
type userCreateRequest struct {
	Username string `json:"username"`
	Name     string `json:"name"`
	Password string `json:"password"`
	Role     string `json:"role"`
}

// userUpdateRequest adalah body PUT /users/{id}; password null = tidak diubah.
type userUpdateRequest struct {
	Name     string  `json:"name"`
	Role     string  `json:"role"`
	IsActive bool    `json:"is_active"`
	Password *string `json:"password"`
}

const userNotFoundMsg = "Pengguna tidak ditemukan"

// UserHandler menangani /users (F8, admin). Tidak ada endpoint hapus (AC-F8-10).
type UserHandler struct {
	uc UserUseCase
}

// NewUserHandler membuat UserHandler.
func NewUserHandler(uc UserUseCase) *UserHandler { return &UserHandler{uc: uc} }

// Register memasang route /users (admin).
func (h *UserHandler) Register(r fiber.Router, g Guards) {
	r.Get("/users", g.admin(h.list)...)
	r.Post("/users", g.admin(h.create)...)
	r.Put("/users/:id", g.admin(h.update)...)
}

func (h *UserHandler) list(c *fiber.Ctx) error {
	var active *bool
	switch strings.ToLower(strings.TrimSpace(c.Query("is_active"))) {
	case "":
	case "true":
		v := true
		active = &v
	case "false":
		v := false
		active = &v
	default:
		return domain.FieldError("is_active", "is_active harus true atau false")
	}
	us, err := h.uc.List(c.UserContext(), active)
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, mapSlice(us, toUserResponse))
}

func (h *UserHandler) create(c *fiber.Ctx) error {
	var req userCreateRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	u, err := h.uc.Create(c.UserContext(), domain.NewUserInput{
		Username: req.Username, Name: req.Name, Password: req.Password, Role: domain.Role(req.Role),
	})
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusCreated, toUserResponse(u))
}

func (h *UserHandler) update(c *fiber.Ctx) error {
	id, err := paramID(c, userNotFoundMsg)
	if err != nil {
		return err
	}
	var req userUpdateRequest
	if err := parseBody(c, &req); err != nil {
		return err
	}
	u, err := h.uc.Update(c.UserContext(), currentUser(c), id, domain.UpdateUserInput{
		Name: req.Name, Role: domain.Role(req.Role), IsActive: req.IsActive, Password: req.Password,
	})
	if err != nil {
		return err
	}
	return sendData(c, fiber.StatusOK, toUserResponse(u))
}

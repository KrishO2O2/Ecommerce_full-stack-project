import { Modal, Button } from "react-bootstrap";
import unplugged from "../assets/unplugged.png";
import { formatPrice } from "../utils/currency";

const CheckoutPopup = ({
  show,
  handleClose,
  cartItems,
  totalPrice,
  handleCheckout,
  checkingOut = false,
  errorMessage = "",
}) => {
  return (
    <Modal show={show} onHide={handleClose} centered>
      <Modal.Header closeButton={!checkingOut}>
        <Modal.Title>Confirm Order</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        {errorMessage && (
          <div className="alert alert-danger small" role="alert">
            {errorMessage}
          </div>
        )}
        <div className="d-flex flex-column gap-3">
          {cartItems.map((item) => (
            <div
              key={item.id}
              className="d-flex align-items-center gap-3 pb-2 border-bottom"
            >
              <img
                src={item.imageUrl || unplugged}
                alt={item.name}
                style={{
                  width: "72px",
                  height: "56px",
                  objectFit: "cover",
                  borderRadius: "8px",
                }}
              />
              <div className="flex-grow-1 min-w-0">
                <div className="fw-semibold text-truncate">{item.name}</div>
                <div className="small text-body-secondary">
                  Qty: {item.quantity} · {formatPrice(item.price)} each
                </div>
              </div>
              <div className="fw-semibold">
                {formatPrice(Number(item.price) * item.quantity)}
              </div>
            </div>
          ))}
          <div className="d-flex justify-content-between align-items-center pt-1">
            <span className="fw-bold">Order Total</span>
            <span className="h5 fw-bold mb-0">{formatPrice(totalPrice)}</span>
          </div>
        </div>
      </Modal.Body>
      <Modal.Footer>
        <Button variant="secondary" onClick={handleClose} disabled={checkingOut}>
          Close
        </Button>
        <Button variant="primary" onClick={handleCheckout} disabled={checkingOut}>
          {checkingOut ? "Placing Order..." : `Place Order (${formatPrice(totalPrice)})`}
        </Button>
      </Modal.Footer>
    </Modal>
  );
};

export default CheckoutPopup;

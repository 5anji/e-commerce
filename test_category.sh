BASE=http://localhost:8080
S=$(date +%s)
H=(-H 'Content-Type: application/json')

# 1) register
echo "=== 1) Registering user e2e_$S@example.com ==="
TOKEN=$(curl -sS -X POST "$BASE/api/auth/register" "${H[@]}" \
  -d "{\"email\":\"e2e_$S@example.com\",\"password\":\"secret123\"}" | jq -r .token)
A=(-H "Authorization: Bearer $TOKEN")
echo "Token acquired: ${TOKEN:0:15}..."
echo ""

# 2) products before
echo "=== 2) Fetching products (before) ==="
curl -sS "$BASE/api/products" "${A[@]}" | jq .
echo "--- Done: products (before) ---"
echo ""

# 3) categories + brands
echo "=== 3) Creating categories & brands ==="
C1=$(curl -sS -X POST "$BASE/api/categories" "${H[@]}" "${A[@]}" -d "{\"name\":\"Peripherals-$S\"}" | jq -r .id)
echo "Created Category 1 (Peripherals-$S): ID=$C1"

C2=$(curl -sS -X POST "$BASE/api/categories" "${H[@]}" "${A[@]}" -d "{\"name\":\"Audio-$S\"}" | jq -r .id)
echo "Created Category 2 (Audio-$S): ID=$C2"

B1=$(curl -sS -X POST "$BASE/api/brands" "${H[@]}" "${A[@]}" -d "{\"name\":\"Keychron-$S\",\"country\":\"China\",\"rating\":4.5}" | jq -r .id)
echo "Created Brand 1 (Keychron-$S): ID=$B1"

B2=$(curl -sS -X POST "$BASE/api/brands" "${H[@]}" "${A[@]}" -d "{\"name\":\"Logitech-$S\",\"country\":\"Switzerland\",\"rating\":4.7}" | jq -r .id)
echo "Created Brand 2 (Logitech-$S): ID=$B2"
echo "--- Done: categories & brands ---"
echo ""

# 4) products after
echo "=== 4) Fetching products (after categories/brands) ==="
curl -sS "$BASE/api/products" "${A[@]}" | jq .
echo "--- Done: products (after) ---"
echo ""

# 4b) optional seed products
echo "=== 4b) Seeding products ==="
echo "Creating Keyboard-$S..."
curl -sS -X POST "$BASE/api/products" "${H[@]}" "${A[@]}" -d "{\"name\":\"Keyboard-$S\",\"price\":89.99,\"stock\":25,\"categoryId\":$C1,\"brandId\":$B1}" | jq .
echo "Creating Headset-$S..."
curl -sS -X POST "$BASE/api/products" "${H[@]}" "${A[@]}" -d "{\"name\":\"Headset-$S\",\"price\":149.50,\"stock\":8,\"categoryId\":$C2,\"brandId\":$B2}" | jq .
echo "--- Done: seeding products ---"
echo ""

# 5) search
echo "=== 5a) Searching products (empty filter) ==="
curl -sS -X POST "$BASE/api/products/search" "${H[@]}" "${A[@]}" -d '{}' | jq .
echo "--- Done: search (empty filter) ---"
echo ""

echo "=== 5b) Searching products (filtered: price 10-200, stock >= 1, C1, B1) ==="
curl -sS -X POST "$BASE/api/products/search" "${H[@]}" "${A[@]}" \
  -d "{\"minPrice\":10,\"maxPrice\":200,\"minStock\":1,\"categoryId\":$C1,\"brandId\":$B1}" | jq .
echo "--- Done: search (filtered) ---"
echo ""
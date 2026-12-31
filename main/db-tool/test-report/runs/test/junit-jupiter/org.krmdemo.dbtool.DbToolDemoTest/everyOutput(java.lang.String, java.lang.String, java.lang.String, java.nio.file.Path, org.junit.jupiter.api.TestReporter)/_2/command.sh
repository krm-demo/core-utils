db-tool query --url jdbc:h2:mem:shop --format json -o sales.json --title Sales \
    "select city, orders, revenue, last_order from sales order by revenue desc"

db-tool query --url jdbc:h2:mem:shop --format yaml -o sales.yaml --title Sales \
    "select city, orders, revenue, last_order from sales order by revenue desc"

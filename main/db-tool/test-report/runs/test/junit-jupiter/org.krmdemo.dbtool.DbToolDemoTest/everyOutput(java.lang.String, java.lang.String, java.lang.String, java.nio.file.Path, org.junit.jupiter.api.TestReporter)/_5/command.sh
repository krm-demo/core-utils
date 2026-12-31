db-tool query --url jdbc:h2:mem:shop --format svg -o sales.svg --title Sales \
    "select city, orders, revenue, last_order from sales order by revenue desc"

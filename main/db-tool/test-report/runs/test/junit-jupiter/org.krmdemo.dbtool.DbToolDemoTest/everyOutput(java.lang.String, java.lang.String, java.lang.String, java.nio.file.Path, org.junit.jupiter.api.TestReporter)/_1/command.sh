db-tool query --url jdbc:h2:mem:shop --format table -o sales.txt --title Sales \
    "select city, orders, revenue, last_order from sales order by revenue desc"

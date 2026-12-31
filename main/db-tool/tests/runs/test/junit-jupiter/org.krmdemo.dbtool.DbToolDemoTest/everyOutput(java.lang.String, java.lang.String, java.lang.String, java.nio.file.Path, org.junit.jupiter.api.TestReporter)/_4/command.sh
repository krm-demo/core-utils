db-tool query --url jdbc:h2:mem:shop --format html -o sales.html --title Sales \
    "select city, orders, revenue, last_order from sales order by revenue desc"
